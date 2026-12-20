import SwiftUI
import MapKit
import Charts
import CoreLocation

struct Home: View {
    @EnvironmentObject var g: Garage
    @Environment(\.dynamicTypeSize) var type
    let style: Int
    var preview = false
    @State private var width: CGFloat = 390
    @State private var street = ""
    @State private var trips: [JSON] = []
    @State private var route: [[CLLocationCoordinate2D]] = []
    @State private var capacity: Double?
    var car: Car { g.car }
    var lock: Action { car.locked == true ? .unlock : .lock }
    var power: Action { car.power == true ? .off : .start }
    var range: String { distance(car.range,miles:g.miles) }
    var percent: String { amount(car.soc,"%") }
    var body: some View {
        Group {
            if preview { content.disabled(true).allowsHitTesting(false) }
            else {
                ScrollView { content }
                    .refreshable { await g.refresh() }
                    .task(id:"\(style)-\(car.date?.timeIntervalSince1970 ?? 0)") { await extras() }
                    .toolbar(.hidden,for:.navigationBar)
            }
        }.background(g.bg.ignoresSafeArea())
            .background(GeometryReader { geometry in Color.clear.onAppear { width = geometry.size.width }.onChange(of:geometry.size.width) { _,w in width = w } })
    }
    var content: some View {
        VStack(spacing:12) {
            if style == 3 { Text("Ready for a drive?").foregroundStyle(.secondary) }
            HStack {
                VStack(alignment:.leading) {
                    Text(g.name).font(.title2.bold())
                    Text(car.date?.formatted(date:.abbreviated,time:.shortened) ?? "–").font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                NavigationLink { StylePicker() } label: { Image(systemName:"square.grid.2x2").frame(width:44,height:44) }.accessibilityLabel("Style")
            }
            switch style {
            case 1: cabin
            case 2: pulse
            case 3: glow
            case 4: dock
            default: studio
            }
            if style != 4 {
                ViewThatFits(in:.horizontal) {
                    HStack { quickActions }
                    VStack { quickActions }
                }.buttonStyle(.bordered).buttonBorderShape(.capsule)
            }
        }.font(.subheadline).padding(.horizontal,14).padding(.vertical,10)
    }
    @ViewBuilder var quickActions: some View {
        Command(power)
        Command(.boot)
        Command(.find)
    }
    func card<V:View>(_ title: String,_ icon: String,@ViewBuilder _ contents: () -> V) -> some View {
        VStack(alignment:.leading,spacing:9) {
            HStack(spacing:6) {
                Image(systemName:icon).frame(width:28,height:28).background(g.accent.opacity(0.15),in:Circle()).foregroundStyle(g.accent)
                Text(tr(title)).font(.caption.bold()).fixedSize(horizontal:false,vertical:true)
            }
            contents()
        }.padding(12).frame(maxWidth:.infinity,maxHeight:.infinity,alignment:.leading)
            .background(g.tile,in:RoundedRectangle(cornerRadius:style == 4 ? 22 : 20))
    }
    func pair<Content:View>(@ViewBuilder _ views: () -> Content) -> some View {
        let layout = type >= .xxLarge || width < (style == 4 ? 375 : 335) ? AnyLayout(VStackLayout(spacing:10)) : AnyLayout(HStackLayout(spacing:10))
        return layout { views() }
    }
    var hero: some View {
        ZStack {
            if style == 0 || style == 4 {
                LinearGradient(colors:[.black,.black,g.bg],startPoint:.top,endPoint:.bottom)
            } else {
                RadialGradient(colors:[g.accent.opacity(0.55),g.bg],center:.center,startRadius:1,endRadius:185)
            }
            VehicleArt(photo:g.photo,tint:g.accent).padding(12)
                .shadow(color:g.accent.opacity(style == 2 ? 0.95 : 0.18),radius:style == 2 ? 18 : 7)
        }.frame(height:style == 4 ? 210 : 170).clipShape(RoundedRectangle(cornerRadius:22))
    }
    var climate: some View {
        card("Interior climate","fan.fill") {
            if car.ac == nil { Command(.climate(true)) } else {
            Toggle(isOn:Binding(get:{ car.ac == true },set:{ g.run(.climate($0)) })) {
                Text(amount(car.inside,"°"))
            }.disabled(g.running != nil).accessibilityLabel("Climate").frame(minHeight:44)
            }
            Temperature()
        }
    }
    var windows: some View {
        card("Windows","wind") {
            Text(car.open.map { tr($0 ? "Open" : "Closed") } ?? "–")
            Command(car.open == true ? .close : .vent).buttonStyle(.bordered).buttonBorderShape(.capsule)
        }
    }
    var locking: some View {
        card(car.locked.map { $0 ? "Locked" : "Unlocked" } ?? "–","lock.fill") {
            Command(lock).buttonStyle(.borderedProminent).buttonBorderShape(.capsule)
        }
    }
    var place: some View {
        NavigationLink { LocationView() } label: {
            VStack(alignment:.leading,spacing:0) {
                miniMap
                Text(street.isEmpty ? tr("Location") : street).padding(10).frame(maxWidth:.infinity,alignment:.leading).background(.black.opacity(0.78)).foregroundStyle(.white)
            }.clipShape(RoundedRectangle(cornerRadius:20))
        }.buttonStyle(.plain)
    }
    @ViewBuilder var miniMap: some View {
        if !preview, let coordinate = car.coordinate {
            Map(interactionModes:[]) {
                Marker(g.name,coordinate:coordinate).tint(g.accent)
                ForEach(route.indices,id:\.self) { i in MapPolyline(coordinates:route[i]).stroke(g.accent,lineWidth:4) }
            }.frame(height:style == 3 ? 142 : 96).allowsHitTesting(false)
        } else {
            Image(systemName:"map").font(.largeTitle).frame(maxWidth:.infinity,minHeight:90).background(g.tile)
        }
    }
    var battery: some View {
        NavigationLink { Charging() } label: {
            card("Battery","bolt.fill") {
                HStack {
                    if style == 2 || style == 3 {
                        ZStack(alignment:.bottom) {
                            Capsule().fill(.secondary.opacity(0.2))
                            Capsule().fill(g.accent.gradient).frame(height:CGFloat(min(100,max(0,car.soc ?? 0))) * 0.68)
                        }.frame(width:22,height:68)
                    }
                    VStack(alignment:.leading) {
                        Text(percent).font(.title2.bold())
                        Text(range).font(.caption)
                    }
                }
                if style == 0 {
                    HStack(spacing:2) {
                        ForEach(0..<10,id:\.self) { i in
                            let soc = car.soc ?? 0
                            let color: Color = soc < 15 ? .red : soc < 30 ? .orange : .green
                            RoundedRectangle(cornerRadius:2).fill(Double(i*10) < soc ? color : Color.secondary.opacity(0.25))
                        }
                        Capsule().frame(width:3,height:10)
                    }.frame(height:23).accessibilityHidden(true)
                }
            }
        }.buttonStyle(.plain)
    }
    var studio: some View {
        Group {
            hero
            pair { climate; windows }
            pair {
                NavigationLink { LocationView() } label: {
                    card("Location","location.fill") { Text(street.isEmpty ? "–" : street) }
                }.buttonStyle(.plain)
                locking
            }
            pair { battery; NavigationLink { LocationView() } label: { miniMap.clipShape(RoundedRectangle(cornerRadius:15)) }.accessibilityLabel("Location") }
                .padding(6).background(g.tile,in:RoundedRectangle(cornerRadius:20))
        }
    }
    var cabin: some View {
        Group {
            ZStack {
                VehicleArt(top:true,tint:g.accent).frame(height:365)
                VStack(spacing:9) {
                    tyreRow(0)
                    HStack(spacing:24) {
                        ForEach(0..<2,id:\.self) { i in
                            VStack(spacing:2) {
                                SeatButton(index:i*2,compact:true)
                                if car.ventilated { SeatButton(index:i*2+1,compact:true) }
                            }
                        }
                    }.environment(\.layoutDirection,.leftToRight)
                    Command(lock,car.locked == nil ? "questionmark" : car.locked == true ? "lock.fill" : "lock.open",compact:true).background(.black,in:Circle())
                    tyreRow(2)
                }
            }
            pair {
                card("Vent 10%","wind") {
                    Toggle("Vent 10%",isOn:Binding(get:{ car.open == true },set:{ g.run($0 ? .vent : .close) })).labelsHidden().frame(minHeight:44)
                    if let fan = car.fan { ReleaseSlider(label:"Fan",value:fan,bounds:1...7) { g.run(.fan($0)) } }
                }.disabled(g.running != nil)
                climate
            }
            NavigationLink { Charging() } label: { Text(percent + "   ·   " + range).frame(minHeight:44) }
            NavigationLink("Location") { LocationView() }
        }
    }
    func tyreRow(_ start: Int) -> some View {
        HStack {
            Text(pressure(car.tyres[start],psi:g.psi))
            Spacer()
            Text(pressure(car.tyres[start+1],psi:g.psi))
        }.font(.caption.bold()).environment(\.layoutDirection,.leftToRight)
    }
    var pulse: some View {
        Group {
            if car.charging {
                HStack {
                    VStack { Text("100%"); Spacer(); Text("0%") }
                    VehicleArt(top:true,tint:g.accent).overlay {
                        GeometryReader { geo in
                            Rectangle().fill(g.accent).frame(height:3).shadow(color:g.accent,radius:6)
                                .offset(y:geo.size.height * CGFloat(1-min(100,max(0,car.soc ?? 0))/100))
                        }
                    }
                    VStack {
                        Text(amount(car.kw," kW",digits:1))
                        if let capacity, let soc = car.soc, let kw = car.kw, kw > 0.5 {
                            Text(amount(max(0,100-soc)*0.6*capacity/kw," min"))
                        }
                    }
                }.frame(height:260)
            } else { hero }
            pair { battery; place }
            NavigationLink { Charging() } label: {
                Image(systemName:"bolt.fill").font(.title2).foregroundStyle(g.bg).frame(width:56,height:56).background(g.accent,in:Circle())
            }.accessibilityLabel("Charging")
            pair {
                climate
                card("Tyre pressure","gauge.medium") { Text(pressure(car.tyres.compactMap { $0 }.min(),psi:g.psi)).font(.title3.bold()) }
            }
            pair { locking; windows }
        }
    }
    var glow: some View {
        Group {
            hero
            place
            pair { battery; climate }
            if car.charging {
                card("Charging","bolt.fill") {
                    Text(amount(car.soc) + "/100").font(.largeTitle.bold())
                    GeometryReader { geo in
                        ZStack(alignment:.leading) {
                            Canvas { ctx,size in
                                for x in stride(from:CGFloat.zero,to:size.width+20,by:6) {
                                    var p = Path(); p.move(to:CGPoint(x:x,y:0)); p.addLine(to:CGPoint(x:x-12,y:20))
                                    ctx.stroke(p,with:.color(.secondary),lineWidth:2)
                                }
                            }
                            Rectangle().fill(g.accent.gradient).frame(width:geo.size.width * CGFloat(min(100,max(0,car.soc ?? 0))/100))
                        }.clipShape(Capsule())
                    }.frame(height:20)
                }
            }
            pair { locking; windows }
            card("This week","chart.bar.fill") { WeekChart(trips:trips,miles:g.miles,tint:g.accent) }
        }
    }
    var dock: some View {
        Group {
            VStack(spacing:-12) {
                hero
                VehicleArt(photo:g.photo,tint:g.accent).scaleEffect(x:1,y:-1).frame(height:90)
                    .mask(LinearGradient(colors:[.white.opacity(0.32),.clear],startPoint:.top,endPoint:.bottom))
            }
            pair {
                VStack {
                    Command(lock,car.locked == nil ? "questionmark" : car.locked == true ? "lock.fill" : "lock.open",compact:true)
                    Capsule().fill(g.accent).frame(width:38,height:65).overlay(Image(systemName:"chevron.up.chevron.down").foregroundStyle(g.bg))
                        .frame(minWidth:48).gesture(DragGesture(minimumDistance:16).onEnded { value in
                            if abs(value.translation.height) > 20 { g.run(value.translation.height < 0 ? .unlock : .lock) }
                        })
                    Text(tr(lock.label))
                }.padding(10).frame(maxWidth:.infinity).background(g.tile,in:RoundedRectangle(cornerRadius:22))
                VStack {
                    Command(.climate(car.ac != true),"fan.fill",compact:true)
                    Text(amount(car.inside,"°")).font(.title2)
                    Temperature()
                }.padding(.vertical,10).frame(maxWidth:.infinity).background(g.tile,in:RoundedRectangle(cornerRadius:22))
                battery
            }
            pair { windows; place.frame(maxWidth:.infinity) }
            HStack(spacing:10) {
                Command(.boot,"shippingbox",compact:true)
                Command(.find,"location",compact:true)
                Command(power,"power",compact:true).padding(6).background(g.accent.opacity(0.22),in:Circle()).offset(y:-9)
                NavigationLink { Charging() } label: { Image(systemName:"bolt").frame(width:44,height:44) }.accessibilityLabel("Charging")
            }.padding(6).background(.thinMaterial,in:Capsule())
        }
    }
    func extras() async {
        street = ""; route = []; trips = []; capacity = nil
        if Store.demo { street = "The Embarcadero"; trips = sampleTrips; route = [sampleRoute]; return }
        if let point = car.coordinate {
            let location = CLLocation(latitude:point.latitude,longitude:point.longitude)
            street = (try? await CLGeocoder().reverseGeocodeLocation(location))?.first?.name ?? ""
        }
        guard !Task.isCancelled, let api = try? Store.api() else { return }
        if style == 2 && car.charging {
            let data = try? await api.request("/api/performance/battery?hours=1&points=2")
            let c = data?.object("current") ?? [:]
            capacity = c.number("estimatedCapacityKwh") ?? c.number("nominalCapacityKwh")
        }
        if style == 3 || style == 4 {
            trips = (try? await api.request("/api/trips?days=" + (style == 4 ? "1" : "7")).rows("trips")) ?? []
            if style == 4 {
                for trip in trips where !Task.isCancelled && timestamp(trip).map({ Calendar.current.isDateInToday($0) }) == true {
                    if let line = try? await gps(trip), line.count > 1 { route.append(line) }
                }
            }
        }
    }
}
