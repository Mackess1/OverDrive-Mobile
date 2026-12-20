import SwiftUI
import WidgetKit

struct Editor: View {
    @EnvironmentObject var g: Garage
    @State private var designs = Store.designs
    @State private var draft: Design
    @State private var original: Design
    @State private var size = 1
    @State private var page = 0
    @State private var saved = false
    let sections = ["Style","Artwork","Text","Clock & date","Color","Border","Layout","Buttons"]
    let sizes = ["Small","Medium","Large","Compact"]
    init() {
        var initial = Store.designs.first ?? Design()
        if Store.designs.isEmpty { initial.name = Store.name }
        _draft = State(initialValue:initial)
        _original = State(initialValue:initial)
    }
    var valid: Bool {
        let name = draft.name.trimmingCharacters(in:.whitespacesAndNewlines)
        return !name.isEmpty && draft != original && !designs.contains { $0.id != draft.id && $0.name.localizedCaseInsensitiveCompare(name) == .orderedSame }
    }
    func select(_ design: Design) { original = design; draft = design; saved = false }
    var body: some View {
        ScrollView {
            VStack(alignment:.leading,spacing:18) {
                HStack {
                    Menu {
                        ForEach(designs) { d in Button(d.name) { select(d) } }
                        if designs.count < 6 {
                            Button("New design") {
                                var d = Design()
                                d.name = g.name + " \(designs.count + 1)"
                                select(d)
                            }
                        }
                        if designs.contains(where:{ $0.id == draft.id }) {
                            Button("Delete design",role:.destructive) {
                                designs.removeAll { $0.id == draft.id }
                                Store.save(designs,"designs")
                                select(designs.first ?? Design())
                                WidgetCenter.shared.reloadAllTimelines()
                            }
                        }
                    } label: { Image(systemName:"ellipsis.circle.fill").font(.title).frame(width:44,height:44) }.accessibilityLabel("Designs")
                    TextField("Design name",text:$draft.name).font(.headline)
                    if saved && draft == original { Image(systemName:"checkmark").accessibilityLabel("Saved") }
                    Button("Save") {
                        draft.name = draft.name.trimmingCharacters(in:.whitespacesAndNewlines)
                        if let i = designs.firstIndex(where:{ $0.id == draft.id }) { designs[i] = draft }
                        else if designs.count < 6 { designs.append(draft) }
                        Store.save(designs,"designs")
                        original = draft; saved = true
                        WidgetCenter.shared.reloadAllTimelines()
                    }.buttonStyle(.borderedProminent).buttonBorderShape(.capsule).disabled(!valid)
                }
                chips(sizes,$size)
                WidgetFace(design:draft,car:g.car,family:[WidgetFamily.systemSmall,.systemMedium,.systemLarge,.accessoryRectangular][size],preview:true)
                    .frame(maxWidth:[CGFloat(158),330,330,160][size])
                    .frame(height:[CGFloat(158),158,345,76][size])
                    .frame(maxWidth:.infinity).allowsHitTesting(false)
                Divider()
                chips(sections,$page)
                Text(tr(sections[page])).font(.headline)
                options
            }.padding()
        }.background(g.bg).navigationTitle("Widget editor").navigationBarTitleDisplayMode(.inline)
    }
    func chips(_ values: [String],_ binding: Binding<Int>) -> some View {
        LazyVGrid(columns:[GridItem(.adaptive(minimum:94),spacing:6)],spacing:6) {
            ForEach(values.indices,id:\.self) { i in
                Button { binding.wrappedValue = i } label: {
                    Text(tr(values[i])).font(.caption.bold()).padding(.horizontal,4)
                        .frame(maxWidth:.infinity,minHeight:44)
                        .foregroundStyle(binding.wrappedValue == i ? g.bg : Color.primary)
                        .background(binding.wrappedValue == i ? g.accent : g.tile,in:Capsule())
                }
            }
        }
    }
    func color(_ title: String,_ key: WritableKeyPath<Design,Int?>,_ fallback: Int) -> some View {
        ColorPicker(tr(title),selection:Binding(get:{ Color(rgb:draft[keyPath:key] ?? fallback) },set:{ draft[keyPath:key] = $0.rgb }),supportsOpacity:false)
    }
    @ViewBuilder var options: some View {
        switch page {
        case 0:
            chips(Design.styles,Binding(get:{ draft.index },set:{ draft.style = $0; draft.background = nil }))
        case 1:
            let art = ["Silhouette","Cabin","Photo","None"]
            chips(art,Binding(get:{ art.firstIndex(of:draft.artwork ?? "") ?? 0 },set:{ draft.artwork = art[$0] }))
        case 2:
            TextField("Caption",text:Binding(get:{ draft.caption ?? "" },set:{ draft.caption = $0 })).textFieldStyle(.roundedBorder)
            color("Text",\.foreground,0xFFFFFF)
        case 3:
            Toggle("Clock",isOn:Binding(get:{ draft.clock ?? true },set:{ draft.clock = $0 }))
            Toggle("Date",isOn:Binding(get:{ draft.date ?? true },set:{ draft.date = $0 }))
        case 4:
            LazyVGrid(columns:[GridItem(.adaptive(minimum:44))]) {
                ForEach(Design.colors,id:\.self) { rgb in
                    Button { draft.background = rgb } label: {
                        Circle().fill(Color(rgb:rgb)).frame(width:44,height:44).overlay(Circle().stroke(.gray))
                            .overlay { if rgb == draft.fill { Image(systemName:"checkmark.circle.fill") } }
                    }.accessibilityLabel(Text(String(format:"#%06X",rgb)))
                }
            }
            color("Custom color",\.background,draft.fill)
        case 5:
            color("Border",\.border,0xFFFFFF)
            Button("Remove border") { draft.border = nil }
        case 6:
            Toggle("Artwork first",isOn:Binding(get:{ draft.flipped ?? (draft.index == 7) },set:{ draft.flipped = $0 }))
        default:
            Text("Medium shows the first five buttons. Large shows up to eight.").font(.footnote)
            ForEach(["lock","climate","find","vent","close","unlock","start","off"],id:\.self) { key in
                Toggle(tr(buttonNames[key] ?? key),isOn:Binding(get:{ draft.actions.contains(key) },set:{ enabled in
                    draft.buttons = enabled ? draft.actions + [key] : draft.actions.filter { $0 != key }
                })).frame(minHeight:44)
            }
        }
    }
}
