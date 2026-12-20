import Foundation
import Network

struct Failure: LocalizedError {
    let errorDescription: String?
    init(_ message: String) { errorDescription = message }
}

final class NoRedirect: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}
struct API {
    typealias Transport = (URLRequest) async throws -> (Data, Int)
    let bases: [String]
    let token: String
    let transport: Transport
    static func normalize(_ raw: String) throws -> String {
        var input = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        while input.hasSuffix("/") { input.removeLast() }
        let explicit = input.contains("://")
        guard !input.isEmpty, !input.contains("\\"), !input.contains("%"),
              var u = URLComponents(string: explicit ? input : "https://" + input),
              let h = u.host?.lowercased(), !h.isEmpty,
              u.user == nil, u.password == nil, u.query == nil, u.fragment == nil,
              (1...65535).contains(u.port ?? 80) else { throw Failure(tr("Invalid address")) }
        let host = h.trimmingCharacters(in: CharacterSet(charactersIn: "[]"))
        let local = IPv4Address(host) != nil || IPv6Address(host) != nil ||
            host.hasSuffix(".local") || (!host.contains(".") && !host.contains(":"))
        if !explicit && local {
            u.scheme = "http"
            if u.port == nil { u.port = 8080 }
        }
        guard u.scheme?.lowercased() == "https" || (local && u.scheme?.lowercased() == "http"),
              let url = u.url else { throw Failure(tr("Invalid address")) }
        return url.absoluteString
    }
    static func loginToken(_ device: String, _ raw: String) throws -> String {
        let id = device.trimmingCharacters(in: .whitespacesAndNewlines)
        let code = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !["","unknown","null"].contains(id.lowercased()), !code.isEmpty else {
            throw Failure(tr("Check the address and access code"))
        }
        return code.hasPrefix(id.lowercased() + "-") ? code : id + "-" + code
    }
    init(_ address: String, _ backup: String = "", token: String = "",
         transport: @escaping Transport = API.send) throws {
        let primary = try Self.normalize(address)
        let second = backup.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? primary : try Self.normalize(backup)
        bases = primary == second ? [primary] : [primary,second]
        self.token = token
        self.transport = transport
    }
    static func send(_ request: URLRequest) async throws -> (Data, Int) {
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForResource = request.timeoutInterval
        config.httpShouldSetCookies = false
        config.urlCache = nil
        let session = URLSession(configuration: config, delegate: NoRedirect(), delegateQueue: nil)
        defer { session.finishTasksAndInvalidate() }
        let (data, response) = try await session.data(for: request)
        return (data, (response as? HTTPURLResponse)?.statusCode ?? 0)
    }
    func request(_ path: String, _ body: JSON? = nil) async throws -> JSON {
        for (index, base) in bases.enumerated() {
            try Task.checkCancellation()
            guard let url = URL(string: base + path) else { throw Failure(tr("Invalid address")) }
            var r = URLRequest(url: url, timeoutInterval: body == nil ? 15 : 60)
            for key in ["skip_zrok_interstitial","ngrok-skip-browser-warning","bypass-tunnel-reminder","X-Pinggy-No-Screen"] {
                r.setValue("true", forHTTPHeaderField: key)
            }
            r.setValue("application/json", forHTTPHeaderField: "Accept")
            r.setValue("OverDriveRemote/1.0", forHTTPHeaderField: "User-Agent")
            if !token.isEmpty { r.setValue("Bearer " + token, forHTTPHeaderField: "Authorization") }
            if let body {
                r.httpMethod = "POST"
                r.httpBody = try JSONSerialization.data(withJSONObject: body)
                r.setValue("application/json", forHTTPHeaderField: "Content-Type")
            }
            do {
                let (data, code) = try await transport(r)
                let json = (try? JSONSerialization.jsonObject(with: data)) as? JSON
                let j = json ?? [:]
                let message = j.feedback.isEmpty ? (code == 401 ? tr("Sign in again") : "HTTP \(code)") : j.feedback
                guard (200..<300).contains(code) else { throw Failure(message) }
                guard json != nil else { throw Failure(tr("Invalid response")) }
                let flags = [j.flag("success"), j.flag("commandSuccess")].compactMap { $0 }
                if flags.contains(false) || (body != nil && !flags.contains(true)) || !j.string("error").isEmpty {
                    throw Failure(j.feedback.isEmpty ? tr("Command failed") : j.feedback)
                }
                return j
            } catch {
                let reason = (error as? URLError)?.code
                guard index + 1 < bases.count, !Task.isCancelled, reason != .cancelled,
                      body == nil || reason == .cannotFindHost || reason == .cannotConnectToHost else { throw error }
            }
        }
        throw Failure(tr("Invalid address"))
    }
    func login(_ code: String) async throws -> String {
        let status = try await request("/auth/status")
        let full = try Self.loginToken(status.string("deviceId"), code)
        let j = try await request("/auth/token", ["token": full])
        let jwt = j.string("jwt")
        guard j.flag("success") == true, !jwt.isEmpty, jwt != "null",
              !jwt.contains("\n"), !jwt.contains("\r") else { throw Failure(tr("Invalid response")) }
        return jwt
    }
    func read() async throws -> Car {
        async let state = request("/api/vehicle/state")
        async let status = request("/status")
        async let surveillance = try? request("/api/surveillance/status")
        let (s,t) = try await (state,status)
        guard ["battery","doors","climate","windows","seats","tyres"].contains(where: { s[$0] is JSON })
                || t["soc"] is JSON || t["gps"] is JSON else { throw Failure(tr("Invalid response")) }
        let sentry = await surveillance
        return Car.parse(s,t,sentry ?? [:])
    }
    func command(_ a: Action, car: Car, temperature: Int) async throws -> String {
        var path = "/api/vehicle/"
        var body: JSON = [:]
        switch a {
        case .lock: path += "lock"
        case .unlock: path += "unlock"
        case .start: path += "power-on"
        case .off: path += "power-off"
        case .boot: path += "trunk"; body = ["action":"open"]
        case .find: path += "find-car"
        case .flash: path += "flash"
        case .vent:
            var message = ""
            for i in 1...4 {
                message = try await command(.window(i,10), car: car, temperature: temperature)
            }
            return message
        case .close: path += "window"; body = ["area":0,"command":2]
        case let .window(i,p): path += "window"; body = ["area":i,"targetPercent":p]
        case let .climate(on):
            path += "climate"
            body = ["action": on ? "power_on" : "power_off"]
            if on { body["temp"] = temperature }
        case let .temp(t): path += "climate"; body = ["action":"set_temp","temp":t]
        case let .fan(f): path += "climate"; body = ["action":"set_fan","fan":f]
        case let .seat(i):
            path += "seat"
            let v = a.updatedSeats(car)
            body = ["action": i % 2 == 0 ? "heating" : "ventilation", "position":1 + i / 2,
                    "level":v[i],"driverHeat":v[0],"driverVent":v[1],"passengerHeat":v[2],"passengerVent":v[3]]
        case let .sentry(on): path = "/api/surveillance/" + (on ? "enable" : "disable")
        case let .cap(p): path += "charge-cap"; body = ["percent":p,"enabled":true]
        }
        return try await request(path, body).feedback
    }
}
