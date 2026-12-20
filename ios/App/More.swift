import SwiftUI
import PhotosUI
import UIKit
import WidgetKit

struct More: View {
    @EnvironmentObject var g: Garage
    @State private var selected: PhotosPickerItem?
    @State private var address = Store.defaults.string(forKey:"address") ?? ""
    @State private var backup = Store.defaults.string(forKey:"backup") ?? ""
    @State private var saving = false
    var body: some View {
        Form {
            Section("Appearance") {
                NavigationLink { StylePicker() } label: { LabeledContent("Style",value:tr(styles[g.style])) }
                Picker("Theme",selection:$g.theme) {
                    ForEach(palettes.indices,id:\.self) { i in Text(tr(palettes[i].0)).tag(i) }
                }
                TextField("Car name",text:$g.name)
                PhotosPicker(selection:$selected,matching:.images) { Label("Car photo",systemImage:"photo") }
                if g.photo != nil { Button("Remove photo") { g.photo = nil; selected = nil } }
            }
            Section("Units") {
                Toggle("Miles",isOn:$g.miles)
                Toggle("PSI",isOn:$g.psi)
            }
            Section("Widgets") {
                NavigationLink("Widget editor") { Editor() }
                Text("Add Overdrive to your Home Screen. Edit the widget to choose a saved design. Sharing requires App Groups and Keychain Sharing.")
                    .font(.footnote)
            }
            if !Store.demo {
                Section("Addresses") {
                    TextField("Car address",text:$address)
                    TextField("Backup address (optional)",text:$backup)
                    Button("Save addresses") {
                        do { _ = try API(address,backup); saving = true }
                        catch { g.message = error.localizedDescription }
                    }.disabled(g.running != nil)
                }.textInputAutocapitalization(.never).autocorrectionDisabled()
            }
            Section("About") {
                Text("Overdrive 0.1.0 (1)")
                Text("Unofficial, not affiliated with BYD")
            }
            Button("Sign out",role:.destructive) { g.signOut() }.disabled(g.running != nil)
        }.navigationTitle("More")
        .navigationDestination(isPresented:$g.editor) { Editor() }
        .confirmationDialog("Send the session to these addresses?",isPresented:$saving,titleVisibility:.visible) {
            Button("Save addresses") {
                guard let api = try? API(address,backup) else { return }
                Store.defaults.set(api.bases[0],forKey:"address")
                Store.defaults.set(api.bases.dropFirst().first,forKey:"backup")
                Task { await g.refresh() }
            }
        }
        .task(id:selected) {
            guard let selected, let data = try? await selected.loadTransferable(type:Data.self),
                  let image = UIImage(data:data), !Task.isCancelled else { return }
            let ratio = min(1,1000/max(image.size.width,image.size.height))
            let size = CGSize(width:image.size.width*ratio,height:image.size.height*ratio)
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            g.photo = UIGraphicsImageRenderer(size:size,format:format).jpegData(withCompressionQuality:0.8) { _ in
                image.draw(in:CGRect(origin:.zero,size:size))
            }
        }.onDisappear { WidgetCenter.shared.reloadAllTimelines() }
    }
}
struct StylePicker: View {
    @EnvironmentObject var g: Garage
    @Environment(\.dismiss) var dismiss
    var body: some View {
        ScrollView {
            LazyVGrid(columns:[GridItem(.adaptive(minimum:148),spacing:12)],spacing:18) {
                ForEach(styles.indices,id:\.self) { i in
                    Button {
                        g.style = i
                        dismiss()
                    } label: {
                        VStack {
                            GeometryReader { geo in
                                Home(style:i,preview:true).frame(width:390,height:940,alignment:.top)
                                    .scaleEffect(geo.size.width/390,anchor:.topLeading)
                            }.aspectRatio(390/855,contentMode:.fit).clipped().accessibilityHidden(true)
                            HStack {
                                Text(tr(styles[i])).bold()
                                if g.style == i { Image(systemName:"checkmark.circle.fill") }
                            }.frame(minHeight:44)
                        }.background(g.tile,in:RoundedRectangle(cornerRadius:18)).clipShape(RoundedRectangle(cornerRadius:18))
                    }.buttonStyle(.plain)
                }
            }.padding()
        }.navigationTitle("Style")
    }
}
