import Foundation
import Security

enum Store {
    static let group = "group.com.overdrive.remote.ios"
    static var shared: Bool { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group) != nil }
    static let defaults = shared ? (UserDefaults(suiteName: group) ?? .standard) : .standard
    static var isWidget: Bool { Bundle.main.bundleURL.pathExtension == "appex" }
    static var session: String { defaults.string(forKey: "session") ?? "" }
    static var demo: Bool { defaults.bool(forKey: "demoMode") }
    static var temp: Int { min(33,max(17,defaults.object(forKey: "temp") as? Int ?? 22)) }
    static var miles: Bool { defaults.bool(forKey: "miles") }
    static var name: String { defaults.string(forKey: "name") ?? "Overdrive" }
    static func load<T: Decodable>(_ key: String) -> T? {
        guard let data = defaults.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(T.self, from: data)
    }
    static func save<T: Encodable>(_ value: T, _ key: String) {
        defaults.set(try? JSONEncoder().encode(value), forKey: key)
    }
    static var cached: Car { load("reading") ?? Car() }
    static var designs: [Design] { load("designs") ?? [] }
    static func query(_ useGroup: Bool) -> [String: Any]? {
        var q: [String: Any] = [kSecClass as String:kSecClassGenericPassword,
                                kSecAttrService as String:"com.overdrive.remote.ios.session",
                                kSecAttrAccount as String:useGroup ? "shared" : "local"]
        if useGroup {
            guard shared, let group = Bundle.main.object(forInfoDictionaryKey: "SharedKeychain") as? String,
                  !group.isEmpty else { return nil }
            q[kSecAttrAccessGroup as String] = group
        }
        return q
    }
    static func token() -> String? {
        for useGroup in (isWidget ? [true] : [true,false]) {
            guard var q = query(useGroup) else { continue }
            q[kSecReturnData as String] = true
            var result: CFTypeRef?
            if SecItemCopyMatching(q as CFDictionary, &result) == errSecSuccess, let data = result as? Data {
                return String(data: data, encoding: .utf8)
            }
        }
        return nil
    }
    static func put(_ token: String) throws {
        for useGroup in [true,false] {
            guard var q = query(useGroup) else { continue }
            SecItemDelete(q as CFDictionary)
            q[kSecValueData as String] = Data(token.utf8)
            q[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            if SecItemAdd(q as CFDictionary,nil) == errSecSuccess { return }
        }
        throw Failure(tr("Cannot save session"))
    }
    static func api() throws -> API {
        guard !demo, !session.isEmpty, let token = token(), !token.isEmpty else { throw Failure(tr("Open the app")) }
        return try API(defaults.string(forKey: "address") ?? "", defaults.string(forKey: "backup") ?? "", token: token)
    }
    static func clear() {
        for useGroup in [true,false] {
            if let q = query(useGroup) { SecItemDelete(q as CFDictionary) }
        }
        for key in ["session","demoMode","reading","photo","designs","address","backup","temp","name","result","pendingVent"] {
            defaults.removeObject(forKey: key)
        }
    }
}

struct Design: Codable, Identifiable, Equatable {
    var id = UUID().uuidString
    var name = "Touring"
    var style: Int?
    var background, foreground, border: Int?
    var artwork, caption: String?
    var clock, date, flipped: Bool?
    var buttons: [String]?
    var actions: [String] { buttons ?? ["lock","climate","find","vent","close"] }
    static let styles = ["Touring","Sport","Minimal","Aurora","Ocean","Sunset","Carbon","Forest","Glacier"]
    static let colors = [0x142332,0x501D2C,0x111111,0x432462,0x073E67,0x76380F,0x343841,0x0B493C,0x234557,
                         0x000000,0x173139,0x414969,0x392940,0x522E31,0x403519,0x233B14,0x0D5857,0x174380,
                         0x481965,0x772954,0x714635,0x21313F,0x334136,0x292148,0xFFFFFF,0xCDDDF1,0xFFD69E]
    var index: Int { min(8,max(0,style ?? 0)) }
    var fill: Int { background ?? Self.colors[index] }
    enum CodingKeys: String, CodingKey { case id,name,style,background,foreground,border,artwork,caption,clock,date,flipped,buttons }
    init() {}
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? id
        name = try c.decodeIfPresent(String.self, forKey: .name) ?? name
        style = try c.decodeIfPresent(Int.self, forKey: .style)
        background = try c.decodeIfPresent(Int.self, forKey: .background)
        foreground = try c.decodeIfPresent(Int.self, forKey: .foreground)
        border = try c.decodeIfPresent(Int.self, forKey: .border)
        artwork = try c.decodeIfPresent(String.self, forKey: .artwork)
        caption = try c.decodeIfPresent(String.self, forKey: .caption)
        clock = try c.decodeIfPresent(Bool.self, forKey: .clock)
        date = try c.decodeIfPresent(Bool.self, forKey: .date)
        flipped = try c.decodeIfPresent(Bool.self, forKey: .flipped)
        buttons = try c.decodeIfPresent([String].self, forKey: .buttons)
    }
}
