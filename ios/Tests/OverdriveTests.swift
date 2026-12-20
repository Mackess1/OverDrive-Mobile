import XCTest
import Foundation

final class OverdriveTests: XCTestCase {
    func testAddresses() throws {
        for (input,output) in [
            (" 192.168.2.4/ ","http://192.168.2.4:8080"),
            ("car.local/car///","http://car.local:8080/car"),
            ("garage:1234","http://garage:1234"),
            ("https://car.local/","https://car.local"),
            ("tunnel.example.org","https://tunnel.example.org"),
            ("[::1]","http://[::1]:8080")
        ] { XCTAssertEqual(try API.normalize(input),output) }
        for value in ["","http://example.org","ftp://garage","https://user@host","car.local?token=x","host#x","http://car.local.example.com"] {
            XCTAssertThrowsError(try API.normalize(value))
        }
    }
    func testToken() throws {
        XCTAssertEqual(try API.loginToken("truck"," ABC "), "truck-abc")
        XCTAssertEqual(try API.loginToken("truck","TRUCK-ABC"), "truck-abc")
        XCTAssertThrowsError(try API.loginToken("unknown","abc"))
        XCTAssertThrowsError(try API.loginToken("car"," "))
    }
    func testReading() throws {
        let raw = #"{"battery":{"soc":null},"windows":{"lf":0,"rr":10},"doors":{"overall":1},"seats":{"heat":[null,1],"cool":[2,0]},"tyres":{"available":true,"fl":{"kPa":250}}}"#
        let state = try XCTUnwrap(JSONSerialization.jsonObject(with:Data(raw.utf8)) as? JSON)
        let car = Car.parse(state,["gps":["lat":0,"lng":12],"soc":["percent":72],"charging":["stateName":"Not charging"]],[:])
        XCTAssertNil(car.coordinate)
        XCTAssertNil(car.lat)
        XCTAssertNil(car.fan)
        XCTAssertEqual(car.soc,72)
        XCTAssertEqual(car.locked,true)
        XCTAssertEqual(car.open,true)
        XCTAssertEqual(car.seats,[nil,2,1,0])
        XCTAssertEqual(car.tyres[0],250)
        XCTAssertFalse(car.charging)
        XCTAssertNil(Car.parse([:],["gps":["lat":10,"lng":0]],[:]).coordinate)
        XCTAssertNil(Car.parse([:],[:],[:]).soc)
        XCTAssertEqual(Action.seat(0).updatedSeats(car),[1,0,1,0])
        XCTAssertEqual(Action.seat(3).updatedSeats(.sample),[1,0,0,0])
    }
    func testVentStopsOnRefusal() async throws {
        var areas: [Int] = []
        let api = try API("car","backup",token:"test") { r in
            XCTAssertEqual(r.timeoutInterval,60)
            XCTAssertEqual(r.value(forHTTPHeaderField:"Authorization"),"Bearer test")
            XCTAssertEqual(r.url?.path,"/api/vehicle/window")
            let body = try XCTUnwrap(JSONSerialization.jsonObject(with:try XCTUnwrap(r.httpBody)) as? JSON)
            areas.append(try XCTUnwrap(body["area"] as? Int))
            XCTAssertEqual(body["targetPercent"] as? Int,10)
            return (Data((areas.count == 2 ? #"{"success":true,"commandSuccess":false,"message":"Jammed"}"# : #"{"success":true}"#).utf8),200)
        }
        do { _ = try await api.command(.vent,car:Car(),temperature:22); XCTFail() }
        catch { XCTAssertEqual(error.localizedDescription,"Jammed") }
        XCTAssertEqual(areas,[1,2])
    }
    func testNoRetry() async throws {
        for reason in [URLError.Code.timedOut,.networkConnectionLost,.notConnectedToInternet] {
            var count = 0
            let api = try API("one","two") { _ in count += 1; throw URLError(reason) }
            do { _ = try await api.command(.lock,car:Car(),temperature:22); XCTFail() }
            catch { XCTAssertEqual((error as? URLError)?.code,reason) }
            XCTAssertEqual(count,1)
        }
    }
    func testSafeFallback() async throws {
        for read in [true,false] {
            var hosts: [String] = []
            let api = try API("one","two") { r in
                hosts.append(r.url?.host ?? "")
                XCTAssertEqual(r.timeoutInterval,read ? 15 : 60)
                if hosts.count == 1 { throw URLError(read ? .timedOut : .cannotConnectToHost) }
                return (Data(#"{"success":true}"#.utf8),200)
            }
            _ = try await api.request("/status",read ? nil : [:])
            XCTAssertEqual(hosts,["one","two"])
        }
    }
    func testLinkAllowList() throws {
        for suffix in ["unlock","start","off"] {
            XCTAssertEqual(Action.link(try XCTUnwrap(URL(string:"overdrive://command/" + suffix)))?.protected,true)
        }
        for url in ["overdrive://command/vent","overdrive://command/lock","overdrive://command/start?x=1","overdrive://command/off/","https://command/start","overdrive://user@command/start","overdrive://command/%75nlock"] {
            XCTAssertNil(Action.link(try XCTUnwrap(URL(string:url))))
        }
    }
    func testLoginHandshake() async throws {
        var paths: [String] = []
        let api = try API("garage") { request in
            let url = try XCTUnwrap(request.url)
            paths.append(url.path)
            XCTAssertNil(url.query)
            XCTAssertNil(request.value(forHTTPHeaderField:"Authorization"))
            XCTAssertEqual(request.value(forHTTPHeaderField:"skip_zrok_interstitial"),"true")
            if url.path == "/auth/status" { return (Data(#"{"deviceId":"car"}"#.utf8),200) }
            let body = try XCTUnwrap(JSONSerialization.jsonObject(with:try XCTUnwrap(request.httpBody)) as? JSON)
            XCTAssertEqual(body.string("token"),"car-example")
            return (Data(#"{"success":true,"jwt":"test-session"}"#.utf8),200)
        }
        let jwt = try await api.login(" EXAMPLE ")
        XCTAssertEqual(jwt,"test-session")
        XCTAssertEqual(paths,["/auth/status","/auth/token"])
    }
    func testFullSeatState() async throws {
        let api = try API("garage") { request in
            let body = try XCTUnwrap(JSONSerialization.jsonObject(with:try XCTUnwrap(request.httpBody)) as? JSON)
            XCTAssertEqual(body.string("action"),"ventilation")
            XCTAssertEqual(body.number("position"),1)
            XCTAssertEqual(body.number("level"),1)
            XCTAssertEqual(body.number("driverHeat"),0)
            XCTAssertEqual(body.number("driverVent"),1)
            XCTAssertEqual(body.number("passengerHeat"),0)
            XCTAssertEqual(body.number("passengerVent"),2)
            return (Data(#"{"commandSuccess":true}"#.utf8),200)
        }
        _ = try await api.command(.seat(1),car:.sample,temperature:22)
    }
    func testDesign() throws {
        var d = try JSONDecoder().decode(Design.self,from:Data("{}".utf8))
        XCTAssertEqual(d.index,0)
        XCTAssertEqual(d.actions.count,5)
        d.caption = "Sunday"; d.buttons = ["lock"]; d.background = 42
        XCTAssertEqual(try JSONDecoder().decode(Design.self,from:JSONEncoder().encode(d)),d)
    }
    func testUnits() {
        XCTAssertEqual(distance(100,miles:true),amount(62.1371," mi",digits:1))
        XCTAssertEqual(pressure(240,psi:false),amount(2.4," bar",digits:1))
        XCTAssertEqual(pressure(240,psi:true),amount(34.81," psi",digits:1))
        XCTAssertEqual(distance(nil,miles:false),"–")
    }
}
