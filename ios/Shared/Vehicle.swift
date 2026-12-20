import Foundation
import CoreLocation

typealias JSON = [String: Any]
extension Dictionary where Key == String, Value == Any {
    func object(_ key: String) -> JSON { self[key] as? JSON ?? [:] }
    func rows(_ key: String) -> [JSON] { self[key] as? [JSON] ?? [] }
    func string(_ key: String) -> String {
        if let n = self[key] as? NSNumber { return n.stringValue }
        return (self[key] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
    }
    func number(_ key: String) -> Double? {
        guard let d = Double(string(key)), d.isFinite else { return nil }
        return d
    }
    func flag(_ key: String) -> Bool? {
        switch string(key).lowercased() {
        case "true", "1": return true
        case "false", "0": return false
        default: return nil
        }
    }
    var feedback: String { string("error").isEmpty ? string("message") : string("error") }
}
func tr(_ key: String) -> String { NSLocalizedString(key, comment: "") }
func amount(_ value: Double?, _ suffix: String = "", digits: Int = 0) -> String {
    guard let value else { return "–" }
    return value.formatted(.number.precision(.fractionLength(digits))) + suffix
}
func distance(_ km: Double?, miles: Bool) -> String {
    amount(km.map { miles ? $0 * 0.621371 : $0 }, miles ? " mi" : " km", digits: 1)
}
func pressure(_ kPa: Double?, psi: Bool) -> String {
    amount(kPa.map { psi ? $0 / 6.894757 : $0 / 100 }, psi ? " psi" : " bar", digits: 1)
}
struct Car: Codable {
    var date: Date?
    var soc, range, kw, inside, lat, lng: Double?
    var locked, ac, power, sentry: Bool?
    var charging = false
    var fan, cap: Int?
    var windows = [Int?](repeating: nil, count: 4)
    var tyres = [Double?](repeating: nil, count: 4)
    var seats = [Int?](repeating: nil, count: 4)
    var ventilated = false
    var coordinate: CLLocationCoordinate2D? {
        guard let lat, let lng, lat != 0, lng != 0 else { return nil }
        let c = CLLocationCoordinate2D(latitude: lat, longitude: lng)
        return CLLocationCoordinate2DIsValid(c) ? c : nil
    }
    var open: Bool? {
        if windows.contains(where: { ($0 ?? 0) > 0 }) { return true }
        return windows.contains(nil) ? nil : false
    }
    static func parse(_ state: JSON, _ status: JSON, _ surveillance: JSON) -> Car {
        var c = Car()
        c.date = Date()
        let b = state.object("battery"), ch = status.object("charging"), gps = status.object("gps")
        c.soc = b.number("soc") ?? status.object("soc").number("percent")
        c.range = b.number("rangeKm") ?? status.object("range").number("elecRangeKm")
        c.kw = ch.number("chargingPowerKW")
        let name = ch.string("stateName").lowercased()
        c.charging = (c.kw ?? 0) > 0.05 || (name.contains("charging") && !name.contains("not"))
        if gps.flag("hasLocation") != false {
            c.lat = gps.number("lat")
            c.lng = gps.number("lng")
            if c.coordinate == nil { c.lat = nil; c.lng = nil }
        }
        c.power = status.flag("acc")
        c.sentry = surveillance.object("status").flag("enabled")
        let lock = state.object("doors").number("overall")
        c.locked = lock == 1 ? true : lock == 2 ? false : nil
        let climate = state.object("climate"), seat = state.object("seats")
        c.ac = climate.flag("acOn")
        c.inside = climate.number("insideTempC")
        c.fan = Int(climate.string("fanLevel"))
        c.ventilated = seat.flag("ventilatedSupported") == true
        for i in 0..<4 {
            let a = seat[i % 2 == 0 ? "heat" : "cool"] as? [Any] ?? []
            if a.indices.contains(i / 2) { c.seats[i] = (a[i / 2] as? NSNumber)?.intValue }
            c.windows[i] = Int(state.object("windows").string(["lf","rf","lr","rr"][i]))
            let t = state.object("tyres")
            if t.flag("available") == true {
                let wheel = t.object(["fl","fr","rl","rr"][i])
                c.tyres[i] = wheel.number("kPa") ?? wheel.number("psi").map { $0 * 6.894757 }
            }
        }
        return c
    }
    static var sample: Car {
        var c = Car()
        c.date = Date()
        c.soc = 78; c.range = 362; c.inside = 24; c.fan = 3
        c.lat = 37.7955; c.lng = -122.3937
        c.ac = true; c.locked = true; c.power = false; c.sentry = true
        c.seats = [1,0,0,2]; c.windows = [0,0,0,0]; c.ventilated = true
        c.tyres = [248,246,250,251]; c.cap = 90
        return c
    }
}
enum Action: Equatable {
    case lock, unlock, start, off, boot, find, flash, vent, close
    case window(Int, Int), climate(Bool), temp(Int), fan(Int), seat(Int), sentry(Bool), cap(Int)
    static func link(_ url: URL) -> Action? {
        ["overdrive://command/unlock": Action.unlock, "overdrive://command/start": .start,
         "overdrive://command/off": .off][url.absoluteString]
    }
    var protected: Bool { [.unlock, .start, .off].contains(self) }
    var label: String {
        switch self {
        case .lock: return "Lock"
        case .unlock: return "Unlock"
        case .start: return "Start car"
        case .off: return "Turn car off"
        case .boot: return "Boot"
        case .find: return "Find car"
        case .flash: return "Flash lights"
        case .vent: return "Vent 10%"
        case .close: return "Close windows"
        case .window: return "Windows"
        case .climate(let on): return on ? "Climate on" : "Climate off"
        case .temp: return "Temperature"
        case .fan: return "Fan"
        case .seat(let i): return ["Driver heat","Driver ventilation","Passenger heat","Passenger ventilation"][i]
        case .sentry(let on): return on ? "Enable sentry" : "Disable sentry"
        case .cap: return "Charge limit"
        }
    }
    func updatedSeats(_ c: Car) -> [Int] {
        var values = c.seats.map { $0 ?? 0 }
        if case let .seat(i) = self {
            values[i] = (values[i] + 1) % 3 // off, low, high
            if values[i] > 0 { values[i ^ 1] = 0 }
        }
        return values
    }
    func simulate(_ c: inout Car) {
        switch self {
        case .lock, .unlock: c.locked = self == .lock
        case .start, .off: c.power = self == .start
        case .vent, .close: c.windows = Array(repeating: self == .vent ? 10 : 0, count: 4)
        case let .window(i, p): c.windows[i - 1] = p
        case let .climate(on): c.ac = on
        case let .fan(f): c.fan = f
        case .seat: c.seats = updatedSeats(c).map { Optional($0) }
        case let .sentry(on): c.sentry = on
        case let .cap(p): c.cap = p
        default: break
        }
        c.date = Date()
    }
}
