import SwiftUI
import Charts
import MapKit
import CoreLocation

let sampleRoute: [CLLocationCoordinate2D] = [(37.786,-122.405),(37.789,-122.402),(37.791,-122.396),(37.7955,-122.3937)]
    .map { CLLocationCoordinate2D(latitude:$0.0,longitude:$0.1) }
var sampleTrips: [JSON] {
    [18,39,12,26,53,32,19].enumerated().map { i,km in
        ["id":i,"startTime":Date().addingTimeInterval(Double(-86400*i)).timeIntervalSince1970*1000,
         "distanceKm":km,"energyPerKm":0.16,"tripCost":Double(km)*0.04,"currency":"USD"] as JSON
    }
}
func timestamp(_ j: JSON) -> Date? {
    guard let value = j.number("startTime") ?? j.number("timestamp") ?? j.number("start"), value > 0 else { return nil }
    return Date(timeIntervalSince1970:value > 10_000_000_000 ? value/1000 : value)
}
func gps(_ trip: JSON) async throws -> [CLLocationCoordinate2D] {
    if Store.demo { return sampleRoute }
    let id = trip.string("id")
    guard !id.isEmpty, id.allSatisfy({ $0.isLetter || $0.isNumber || $0 == "-" || $0 == "_" }) else { throw Failure(tr("Invalid response")) }
    let response = try await Store.api().request("/api/trips/" + id + "/gps")
    return (response["gps"] as? [Any] ?? []).compactMap { row in
        guard let p = row as? [Any], p.count >= 2, let a = p[0] as? Double, let b = p[1] as? Double,
              a != 0 || b != 0 else { return nil }
        let c = CLLocationCoordinate2D(latitude:a,longitude:b)
        return CLLocationCoordinate2DIsValid(c) ? c : nil
    }
}
struct WeekChart: View {
    let trips: [JSON]
    let miles: Bool
    let tint: Color
    var body: some View {
        let cal = Calendar.current
        let days = (-6...0).compactMap { cal.date(byAdding:.day,value:$0,to:cal.startOfDay(for:Date())) }
        if trips.isEmpty { Text("–") }
        else {
            Text(miles ? "mi" : "km")
            Chart(days,id:\.self) { day in
                let km = trips.filter { row in timestamp(row).map { cal.isDate($0,inSameDayAs:day) } ?? false }
                    .compactMap { $0.number("distanceKm") }.reduce(0,+)
                BarMark(x:.value("Day",day,unit:.day),y:.value("Distance",km * (miles ? 0.621371 : 1)))
                    .foregroundStyle(cal.isDateInToday(day) ? tint : tint.opacity(0.4)).cornerRadius(5)
            }.frame(height:140)
        }
    }
}
struct TripSummary: View {
    @EnvironmentObject var g: Garage
    let row: JSON
    var body: some View {
        let km = row.number("distanceKm")
        let calculated = km.flatMap { d in row.number("energyPerKm").map { d * $0 } }
        let energy = row.number("energyKwh") ?? row.number("energyUsedKwh") ?? row.number("energyConsumedKwh") ?? calculated
        VStack(alignment:.leading,spacing:5) {
            Text(timestamp(row)?.formatted() ?? "–").font(.headline)
            Text(distance(km,miles:g.miles) + " · " + amount(energy," kWh",digits:2))
            if let cost = row.number("tripCost") ?? row.number("cost") { Text(amount(cost," " + row.string("currency"),digits:2)) }
        }
    }
}
struct TripDetail: View {
    let row: JSON
    @State private var line: [CLLocationCoordinate2D] = []
    @State private var error = ""
    var body: some View {
        VStack {
            TripSummary(row:row).padding()
            if line.count > 1 {
                Map {
                    MapPolyline(coordinates:line).stroke(.blue,lineWidth:5)
                    Marker("Start",coordinate:line[0])
                    Marker("End",coordinate:line[line.count-1])
                }
            } else if !error.isEmpty { Text(error) } else { ProgressView() }
        }.navigationTitle("Trip").task {
            do { line = try await gps(row); if line.count < 2 { error = tr("No route") } }
            catch let problem { error = problem.localizedDescription }
        }
    }
}
struct Activity: View {
    @EnvironmentObject var g: Garage
    @State private var days = 7
    @State private var trips: [JSON] = []
    @State private var events: [JSON] = []
    @State private var problem = ""
    var body: some View {
        List {
            Section {
                NavigationLink("Charging sessions") { Charging() }
                Command(.sentry(g.car.sentry != true),"shield")
                if g.car.sentry == nil { Command(.sentry(false),"shield.slash") }
            }
            if !problem.isEmpty { Text(problem) }
            Section("Recent events") {
                if events.isEmpty { Text("–") }
                ForEach(events.indices,id:\.self) { i in
                    let row = events[i]
                    Label((timestamp(row)?.formatted() ?? row.string("timeFormatted")) + " · " + tr(row.string("type")),systemImage:"shield")
                }
            }
            Section("Trips") {
                Picker("Period",selection:$days) { Text("7 days").tag(7); Text("30 days").tag(30) }.pickerStyle(.segmented)
                if trips.isEmpty { Text("–") }
                ForEach(trips.indices,id:\.self) { i in
                    NavigationLink { TripDetail(row:trips[i]) } label: { TripSummary(row:trips[i]) }
                }
            }
        }.navigationTitle("Activity").task(id:days) { await load() }.refreshable { await g.refresh(); await load() }
    }
    func load() async {
        problem = ""
        if Store.demo {
            trips = sampleTrips
            events = [["type":"proximity","timestamp":Date().addingTimeInterval(-3600).timeIntervalSince1970]]
            return
        }
        do { trips = try await Store.api().request("/api/trips?days=\(days)").rows("trips") }
        catch { if !Task.isCancelled { trips = []; problem = error.localizedDescription } }
        guard !Task.isCancelled else { return }
        do {
            events = try await Store.api().request("/api/recordings?page=1&pageSize=60").rows("recordings")
                .filter { ["sentry","proximity"].contains($0.string("type")) }
        } catch { problem = error.localizedDescription }
    }
}
struct Charging: View {
    @EnvironmentObject var g: Garage
    @State private var rows: [JSON] = []
    @State private var cap: Int?
    @State private var problem = ""
    var body: some View {
        List {
            Section("Battery") {
                Text(amount(g.car.soc,"%") + " · " + amount(g.car.kw," kW",digits:1))
                if let cap {
                    ReleaseSlider(label:"Charge limit",value:cap,bounds:50...100) { g.run(.cap(Int((Double($0)/5).rounded())*5)) }
                        .disabled(g.running != nil)
                }
            }
            Section("Charging sessions") {
                if !problem.isEmpty { Text(problem) }
                if rows.isEmpty { Text("–") }
                ForEach(rows.indices,id:\.self) { i in
                    let row = rows[i]
                    let energy = row.number("energyKwh") ?? row.number("energyAddedKwh") ?? row.number("energyAdded") ?? row.number("kwh")
                    VStack(alignment:.leading) {
                        Text(timestamp(row)?.formatted() ?? "–").bold()
                        Text(amount(energy," kWh",digits:1) + " · " + amount(row.number("avgPowerKw") ?? row.number("avgPower")," kW",digits:1))
                        if let cost = row.number("cost") { Text(amount(cost," " + row.string("currency"),digits:2)) }
                    }
                }
            }
        }.navigationTitle("Charging").task(id:g.car.date) { await load() }.refreshable { await g.refresh() }
    }
    func load() async {
        problem = ""
        if Store.demo {
            cap = g.car.cap
            rows = [["startTime":Date().addingTimeInterval(-86400).timeIntervalSince1970,"energyKwh":38,"avgPowerKw":6.8]]
            return
        }
        do {
            let api = try Store.api()
            let j = try? await api.request("/api/vehicle/charge-cap")
            if let j, j.flag("supported") != false, let percent = Int(j.string("percent")), (50...100).contains(percent) { cap = percent }
            rows = try await api.request("/api/charging?days=30&limit=100").rows("sessions")
        } catch { problem = error.localizedDescription }
    }
}
final class Position: NSObject, ObservableObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    @Published var current: CLLocation?
    func locate() {
        manager.delegate = self
        if manager.authorizationStatus == .notDetermined { manager.requestWhenInUseAuthorization() }
        else { locationManagerDidChangeAuthorization(manager) }
    }
    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        if [.authorizedAlways,.authorizedWhenInUse].contains(manager.authorizationStatus) { manager.requestLocation() }
    }
    func locationManager(_ manager: CLLocationManager,didUpdateLocations locations: [CLLocation]) { current = locations.last }
    func locationManager(_ manager: CLLocationManager,didFailWithError error: Error) {}
}
struct LocationView: View {
    @EnvironmentObject var g: Garage
    @StateObject private var position = Position()
    var body: some View {
        Group {
            if let point = g.car.coordinate {
                Map { Marker(g.name,coordinate:point); UserAnnotation() }
                    .safeAreaInset(edge:.bottom) {
                        VStack {
                            let location = CLLocation(latitude:point.latitude,longitude:point.longitude)
                            Text(distance(position.current.map { $0.distance(from:location)/1000 },miles:g.miles))
                            Button("Walk there") {
                                let item = MKMapItem(placemark:MKPlacemark(coordinate:point))
                                item.name = g.name
                                item.openInMaps(launchOptions:[MKLaunchOptionsDirectionsModeKey:MKLaunchOptionsDirectionsModeWalking])
                            }.buttonStyle(.borderedProminent)
                        }.padding().background(.regularMaterial,in:RoundedRectangle(cornerRadius:20))
                    }.onAppear { position.locate() }
            } else { ContentUnavailableView("Location unavailable",systemImage:"map") }
        }.navigationTitle("Location")
    }
}
