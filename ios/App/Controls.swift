import SwiftUI

struct Command: View {
    @EnvironmentObject var g: Garage
    let action: Action
    var icon: String?
    var onlyIcon: Bool
    init(_ action: Action,_ icon: String? = nil, compact: Bool = false) {
        self.action = action; self.icon = icon; self.onlyIcon = compact
    }
    var body: some View {
        Button { g.run(action) } label: {
            HStack {
                if g.running == action { ProgressView() }
                else if let icon { Image(systemName:icon) }
                if !onlyIcon { Text(tr(action.label)).fixedSize(horizontal:false,vertical:true) }
            }.frame(minWidth:44,minHeight:44)
        }.accessibilityLabel(Text(tr(action.label))).disabled(g.running != nil)
    }
}
struct ReleaseSlider: View {
    let label: String
    let value: Int?
    let bounds: ClosedRange<Double>
    let send: (Int) -> Void
    @State private var draft: Double?
    var body: some View {
        VStack(alignment:.leading) {
            Text(tr(label) + " · " + amount(draft ?? value.map { Double($0) }))
            Slider(value:Binding(get:{ draft ?? Double(value ?? Int(bounds.lowerBound)) },set:{ draft = $0 }),
                   in:bounds,step:1,onEditingChanged:{ editing in
                if !editing, let draft { send(Int(draft)); self.draft = nil }
            }).accessibilityLabel(Text(tr(label))).frame(minHeight:44)
        }
    }
}
struct Controls: View {
    @EnvironmentObject var g: Garage
    var body: some View {
        List {
            Section {
                ForEach(Array([Action.lock,.unlock,.vent,.close,.boot,.find,.flash,.start,.off].enumerated()),id:\.offset) { i,a in
                    Command(a,["lock","lock.open","wind","rectangle","shippingbox","location","lightbulb","power","power.circle"][i])
                }
            }
            Section("Windows") {
                ForEach(0..<4,id:\.self) { i in
                    ReleaseSlider(label:["Front left %","Front right %","Rear left %","Rear right %"][i],value:g.car.windows[i],bounds:0...100) {
                        g.run(.window(i+1,$0))
                    }.disabled(g.running != nil)
                }
            }
            NavigationLink { LocationView() } label: { Label("Location",systemImage:"map") }
        }.navigationTitle("Controls").refreshable { await g.refresh() }
    }
}
struct Temperature: View {
    @EnvironmentObject var g: Garage
    var body: some View {
        HStack(spacing:0) {
            Command(.temp(g.temp-1),"minus",compact:true).disabled(g.temp <= 17).accessibilityLabel("Decrease temperature")
            Text("\(g.temp)°").bold().monospacedDigit()
            Command(.temp(g.temp+1),"plus",compact:true).disabled(g.temp >= 33).accessibilityLabel("Increase temperature")
        }
    }
}
struct SeatButton: View {
    @EnvironmentObject var g: Garage
    let index: Int
    var compact = false
    var body: some View {
        let action = Action.seat(index)
        let level = g.car.seats[index]
        Button { g.run(action) } label: {
            HStack(spacing:3) {
                Image(systemName:index % 2 == 0 ? "flame.fill" : "fan.fill")
                if !compact { Text(tr(action.label)) }
                Text(level.map(String.init) ?? "–")
            }.frame(minWidth:44,minHeight:44)
                .foregroundStyle((level ?? 0) > 0 ? (index % 2 == 0 ? Color.orange : Color.cyan) : g.accent)
                .background(compact ? Color.black.opacity(0.77) : Color.clear,in:Circle())
        }.disabled(g.running != nil).accessibilityLabel(Text(tr(action.label))).accessibilityValue(Text(level.map(String.init) ?? "–"))
    }
}
struct Climate: View {
    @EnvironmentObject var g: Garage
    var body: some View {
        List {
            Section("Interior climate") {
                LabeledContent("Inside",value:amount(g.car.inside," °C",digits:1))
                Command(.climate(g.car.ac != true),"fan")
                if g.car.ac == nil { Command(.climate(false),"fan.slash") }
                Temperature()
                ReleaseSlider(label:"Fan",value:g.car.fan,bounds:1...7) { g.run(.fan($0)) }.disabled(g.running != nil)
            }
            Section("Seats") {
                ForEach(0..<4,id:\.self) { i in
                    if i % 2 == 0 || g.car.ventilated { SeatButton(index:i) }
                }
            }
        }.navigationTitle("Climate").refreshable { await g.refresh() }
    }
}
