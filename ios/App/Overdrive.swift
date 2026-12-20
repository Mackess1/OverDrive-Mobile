import SwiftUI
import LocalAuthentication
import WidgetKit

let styles = ["Studio","Cabin","Pulse","Glow","Dock"]
let palettes: [(String,Int,Int,Int)] = [
    ("Coxy Teal",0x0B1C22,0x12292F,0x5EEAD4),("Midnight Blue",0x0A1220,0x111E33,0x68B5FF),
    ("Ember",0x14100D,0x211A15,0xFF9A4D),("Violet",0x120E1E,0x1D172F,0xB59CFF),
    ("Graphite",0x0A0C0F,0x15191F,0x4ADE80),("Arctic",0xF2F6FA,0xFFFFFF,0x0062CC),
    ("Pure Black",0,0x0B0B0B,0xFFFFFF),("Ice Cyan",0x040D15,0x081C29,0x35CFFF),
    ("Emerald Night",0x051510,0x09231E,0x2FE3A0),("Deep Lagoon",0x020B0C,0x052021,0x20D5C4)
]
@MainActor final class Garage: ObservableObject {
    @Published var connected = !Store.session.isEmpty && (Store.demo || Store.token() != nil)
    @Published var car = Store.cached
    @Published var tab = "home"
    @Published var editor = false
    @Published var offline = false
    @Published var message = ""
    @Published var pending: Action?
    @Published var running: Action?
    @Published var temp = Store.temp
    @Published var style = Store.defaults.integer(forKey:"look") { didSet { Store.defaults.set(style,forKey:"look") } }
    @Published var theme = Store.defaults.integer(forKey:"theme") { didSet { Store.defaults.set(theme,forKey:"theme") } }
    @Published var name = Store.name { didSet { Store.defaults.set(name,forKey:"name") } }
    @Published var photo = Store.defaults.data(forKey:"photo") { didSet { Store.defaults.set(photo,forKey:"photo") } }
    @Published var miles = Store.miles { didSet { Store.defaults.set(miles,forKey:"miles") } }
    @Published var psi = Store.defaults.bool(forKey:"psi") { didSet { Store.defaults.set(psi,forKey:"psi") } }
    var palette: (String,Int,Int,Int) { palettes[theme] }
    var bg: Color { Color(rgb:palette.1) }
    var tile: Color { Color(rgb:palette.2) }
    var accent: Color { Color(rgb:palette.3) }
    private var revision = 0
    init() {
        #if DEBUG
        let args = ProcessInfo.processInfo.arguments
        func value(_ key: String) -> String? {
            guard let i = args.firstIndex(of:key), i+1 < args.count else { return nil }
            return args[i+1]
        }
        if args.contains("-demo"), Store.session.isEmpty || Store.demo {
            demo()
            style = min(4,max(0,Int(value("-style") ?? "") ?? 0))
            theme = [7,7,8,7,9][style]
            let selected = value("-tab") ?? "home"
            editor = selected == "editor"
            tab = editor ? "more" : selected
        }
        #endif
    }
    func demo() {
        Store.defaults.set(true,forKey:"demoMode")
        Store.defaults.set(UUID().uuidString,forKey:"session")
        car = .sample
        temp = 22
        Store.save(car,"reading")
        connected = true
        offline = false
    }
    func signOut() {
        revision += 1
        Store.clear()
        connected = false; pending = nil; running = nil; message = ""
        car = Car(); photo = nil; name = "Overdrive"; temp = 22; tab = "home"; offline = false
        WidgetCenter.shared.reloadAllTimelines()
    }
    func refresh() async {
        guard connected else { return }
        if Store.demo { car = Store.cached; return }
        revision += 1
        let current = revision
        do {
            let fresh = try await Store.api().read()
            guard current == revision else { return }
            car = fresh
            Store.save(car,"reading")
            offline = false
            WidgetCenter.shared.reloadAllTimelines()
        } catch {
            if current == revision && !Task.isCancelled { offline = true; if message.isEmpty { message = error.localizedDescription } }
        }
    }
    func run(_ a: Action, confirmed: Bool = false) {
        guard connected, running == nil else { return }
        if !confirmed && (a == .boot || a == .vent) { pending = a; return }
        running = a
        let session = Store.session
        Task {
            defer { if session == Store.session { running = nil } }
            do {
                if a.protected {
                    let ok = try await LAContext().evaluatePolicy(.deviceOwnerAuthentication,localizedReason:tr(a.label))
                    guard ok else { return }
                }
                guard session == Store.session else { return }
                var result = ""
                if Store.demo {
                    a.simulate(&car)
                    Store.save(car,"reading")
                } else {
                    result = try await Store.api().command(a,car:car,temperature:temp)
                }
                guard session == Store.session else { return }
                if case let .temp(t) = a { temp = t; Store.defaults.set(t,forKey:"temp") }
                message = result.isEmpty ? tr(a.label) + " · " + tr("Done") : result
            } catch { if session == Store.session { message = error.localizedDescription } }
            if session == Store.session { await refresh(); WidgetCenter.shared.reloadAllTimelines() }
        }
    }
}
@main
@MainActor
struct Overdrive: App {
    @StateObject private var g = Garage()
    @Environment(\.scenePhase) var phase
    var body: some Scene {
        WindowGroup {
            Group {
                if g.connected {
                    TabView(selection:$g.tab) {
                        NavigationStack { Home(style:g.style) }.tabItem { Label("Home",systemImage:"house") }.tag("home")
                        NavigationStack { Controls() }.tabItem { Label("Controls",systemImage:"switch.2") }.tag("controls")
                        NavigationStack { Climate() }.tabItem { Label("Climate",systemImage:"fan") }.tag("climate")
                        NavigationStack { Activity() }.tabItem { Label("Activity",systemImage:"chart.bar") }.tag("activity")
                        NavigationStack { More() }.tabItem { Label("More",systemImage:"ellipsis") }.tag("more")
                    }
                    .safeAreaInset(edge:.top,spacing:0) {
                        if Store.demo || g.offline || g.running != nil {
                            HStack {
                                if Store.demo { Text("Demo").bold() }
                                if g.offline { Label("Offline",systemImage:"wifi.slash") }
                                if let action = g.running { ProgressView(); Text(tr(action.label)) }
                            }.font(.caption).frame(maxWidth:.infinity).padding(4).background(.thinMaterial)
                        }
                    }
                    .task { await g.refresh() }
                    .onChange(of:phase) { _,new in if new == .active && g.running == nil { Task { await g.refresh() } } }
                    .onOpenURL { url in if let a = Action.link(url) { g.run(a) } }
                    .confirmationDialog(g.pending.map { tr($0.label) } ?? "",isPresented:Binding(get:{ g.pending != nil },set:{ if !$0 { g.pending = nil } }),titleVisibility:.visible,presenting:g.pending) { a in
                        Button(tr(a.label)) { g.run(a,confirmed:true) }
                        Button("Cancel",role:.cancel) {}
                    }
                } else { Connect() }
            }
            .alert("Overdrive",isPresented:Binding(get:{ !g.message.isEmpty },set:{ if !$0 { g.message = "" } })) {
                Button("OK") { g.message = "" }
            } message: { Text(g.message) }
            .environmentObject(g).tint(g.accent).preferredColorScheme(g.theme == 5 ? .light : .dark)
        }
    }
}
