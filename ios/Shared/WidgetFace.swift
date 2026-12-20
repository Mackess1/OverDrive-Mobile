import SwiftUI
import AppIntents
import WidgetKit

struct CarIntent: AppIntent {
    static var title: LocalizedStringResource = "Car control"
    static var authenticationPolicy: IntentAuthenticationPolicy { .requiresAuthentication }
    static var isDiscoverable: Bool { false }
    @Parameter(title: "Control") var control: String
    @Parameter(title: "Session") var session: String
    init() {}
    init(_ control: String) { self.control = control; session = Store.session }
    func perform() async throws -> some IntentResult {
        guard !session.isEmpty, session == Store.session, Store.shared else { return .result() }
        let d = Store.defaults
        defer { WidgetCenter.shared.reloadAllTimelines() }
        var car = Store.cached
        let action: Action
        switch control {
        case "lock": action = .lock
        case "on": action = .climate(true)
        case "offClimate": action = .climate(false)
        case "find": action = .find
        case "close": action = .close
        case "vent":
            d.set(Date().addingTimeInterval(45), forKey:"pendingVent")
            d.set(tr("Confirm vent"), forKey:"result")
            return .result()
        case "confirm":
            guard let date = d.object(forKey:"pendingVent") as? Date, date > Date() else {
                d.set(tr("Confirmation expired"),forKey:"result")
                return .result()
            }
            action = .vent
        default: return .result()
        }
        d.removeObject(forKey:"pendingVent")
        var result = tr("Done")
        if Store.demo {
            action.simulate(&car)
        } else {
            guard let api = try? Store.api() else { return .result() }
            do {
                let message = try await api.command(action, car:car, temperature:Store.temp)
                if !message.isEmpty { result = message }
            } catch { result = error.localizedDescription }
            if session == Store.session, let fresh = try? await api.read() { car = fresh }
        }
        if session == Store.session {
            Store.save(car,"reading")
            d.set(result,forKey:"result")
        }
        return .result()
    }
}
struct WidgetFace: View {
    let design: Design
    let car: Car
    let family: WidgetFamily
    var preview = false
    var available = true
    var demo = Store.demo
    var result = ""
    var large: Bool { family == .systemLarge }
    var small: Bool { family == .systemSmall }
    var percent: String { amount(car.soc,"%") }
    var stamp: String { car.date?.formatted(date:.omitted,time:.shortened) ?? "–" }
    var title: String { (demo ? tr("Demo") + " · " : "") + design.name }
    var body: some View {
        if !available { Text("Open the app") }
        else {
            switch family {
            case .accessoryInline: Text("\(demo ? tr("Demo") : design.name) · \(percent) · \(stamp)")
            case .accessoryRectangular:
                VStack(alignment:.leading) {
                    Text(title).bold()
                    Text(percent + " · " + distance(car.range,miles:Store.miles))
                    Text(stamp).font(.caption2)
                }
            case .accessoryCircular:
                Gauge(value:min(100,max(0,car.soc ?? 0)),in:0...100) {
                    Text(demo ? tr("Demo") + " " + stamp : stamp)
                } currentValueLabel: { Text(percent) }
                .gaugeStyle(.accessoryCircular)
                .accessibilityLabel(title + " " + stamp)
            default: panel
            }
        }
    }
    var panel: some View {
        let fill = Color(rgb:design.fill)
        let ink = Color(rgb:design.foreground ?? 0xFFFFFF)
        let index = design.index
        let accent = Color(rgb:[0x99DDFF,0xFF6156,0xFFFFFF,0xBA93FF,0x45CCFF,0xFFAD42,0xADB5BD,0x5BFFAF,0xB2FAFF][index])
        return VStack(spacing:2) {
            HStack(spacing:4) {
                if (design.flipped ?? (index == 7)) && !small { art(accent) }
                VStack(alignment:.leading,spacing:1) {
                    Text(title).font(index == 1 ? .headline.italic() : .headline).lineLimit(1)
                    if let caption = design.caption, !caption.isEmpty { Text(caption).font(.caption).lineLimit(1) }
                    if design.clock != false { Text(Date(),style:.time).font(large ? .largeTitle : .title3).monospacedDigit() }
                    if design.date != false { Text(Date().formatted(.dateTime.weekday().month().day())).font(.caption2) }
                    Text(percent + " · " + distance(car.range,miles:Store.miles)).bold().font(.caption)
                    Text(stamp + (result.isEmpty ? "" : " · " + result)).font(.caption2).lineLimit(large ? 3 : 1).accessibilityLabel(Text(stamp + " " + result))
                }.frame(maxWidth:.infinity,alignment:.leading).layoutPriority(1)
                if !(design.flipped ?? (index == 7)) && !small { art(accent) }
            }
            if small || large { art(accent) }
            if !small && !design.actions.isEmpty {
                LazyVGrid(columns:Array(repeating:GridItem(.flexible(minimum:44),spacing:2),count:min(5,design.actions.count)),spacing:2) {
                    ForEach(Array(design.actions.prefix(large ? 8 : 5)),id:\.self) { key in
                        control(key).buttonStyle(.plain)
                    }
                }
            }
        }
        .fontDesign(index == 6 ? Font.Design.monospaced : index == 7 ? Font.Design.serif : index == 0 ? Font.Design.default : Font.Design.rounded)
        .minimumScaleFactor(0.65).padding(8).frame(maxWidth:.infinity,maxHeight:.infinity)
        .foregroundStyle(ink)
        .background {
            ZStack {
                fill
                switch index {
                case 1:
                    HStack(spacing:6) {
                        Rectangle().fill(accent.opacity(0.25)).frame(width:24)
                        Rectangle().fill(accent.opacity(0.5)).frame(width:6)
                    }.rotationEffect(.degrees(24)).offset(x:50)
                case 2: EmptyView()
                case 3:
                    AngularGradient(colors:[.clear,accent.opacity(0.45),.clear,.cyan.opacity(0.3),.clear],center:.bottomTrailing)
                case 4:
                    ForEach(0..<5,id:\.self) { i in
                        Circle().stroke(accent.opacity(0.2),lineWidth:2).scaleEffect(0.8 + CGFloat(i)*0.35).offset(x:110,y:52)
                    }
                case 5:
                    LinearGradient(colors:[accent.opacity(0.75),.clear],startPoint:.bottom,endPoint:.top)
                case 6:
                    Canvas { ctx, size in
                        for x in stride(from:CGFloat.zero,to:size.width+size.height,by:9) {
                            var path = Path()
                            path.move(to:CGPoint(x:x,y:0))
                            path.addLine(to:CGPoint(x:x-size.height,y:size.height))
                            ctx.stroke(path,with:.color(.black.opacity(0.18)),lineWidth:4)
                        }
                    }
                case 7:
                    RadialGradient(colors:[accent.opacity(0.4),.clear],center:.leading,startRadius:0,endRadius:180)
                case 8:
                    Rectangle().fill(accent.opacity(0.2)).rotationEffect(.degrees(45)).offset(x:94,y:38)
                default:
                    LinearGradient(colors:[.clear,accent.opacity(0.24)],startPoint:.topLeading,endPoint:.trailing)
                }
            }
        }
        .overlay(RoundedRectangle(cornerRadius:21).strokeBorder(Color(rgb:design.border ?? 0).opacity(design.border == nil ? 0 : 1),lineWidth:3))
        .clipShape(RoundedRectangle(cornerRadius:21))
    }
    @ViewBuilder func art(_ accent: Color) -> some View {
        if design.artwork != "None" {
            VehicleArt(top:design.artwork == "Cabin",photo:design.artwork == "Photo" ? Store.defaults.data(forKey:"photo") : nil,tint:accent)
                .shadow(color:accent.opacity(0.4),radius:6)
        }
    }
    @ViewBuilder func control(_ key: String) -> some View {
        let pending = key == "vent" && (Store.defaults.object(forKey:"pendingVent") as? Date ?? .distantPast) > Date()
        let command = key == "climate" ? (car.ac == true ? "offClimate" : "on") : pending ? "confirm" : key
        let icon = pending ? "checkmark" : (buttonIcons[key] ?? "car")
        let label = pending ? "Confirm vent" : key == "climate" ? Action.climate(car.ac != true).label : (buttonNames[key] ?? key)
        let face = Image(systemName:icon).frame(minWidth:44,minHeight:44).background(.white.opacity(0.14),in:Circle()).accessibilityLabel(Text(tr(label)))
        if preview { face }
        else if ["unlock","start","off"].contains(key), let url = URL(string:"overdrive://command/" + key) {
            Link(destination:url) { face }
        } else { Button(intent:CarIntent(command)) { face } }
    }
}
let buttonIcons = ["lock":"lock.fill","climate":"fan.fill","find":"location.fill","vent":"wind","close":"rectangle.fill","unlock":"lock.open.fill","start":"power","off":"power.circle.fill"]
let buttonNames = ["lock":"Lock","climate":"Climate","find":"Find car","vent":"Vent 10%","close":"Close windows","unlock":"Unlock","start":"Start car","off":"Turn car off"]
