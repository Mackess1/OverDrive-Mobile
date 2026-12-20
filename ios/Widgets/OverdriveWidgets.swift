import AppIntents
import WidgetKit
import SwiftUI

struct SavedDesign: AppEntity {
    static var typeDisplayRepresentation: TypeDisplayRepresentation = "Design"
    static var defaultQuery = Designs()
    var id: String
    var name: String
    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title:"\(name)") }
}
struct Designs: EntityQuery {
    func entities(for identifiers: [String]) async throws -> [SavedDesign] {
        try await suggestedEntities().filter { identifiers.contains($0.id) }
    }
    func suggestedEntities() async throws -> [SavedDesign] {
        Store.designs.map { SavedDesign(id:$0.id,name:$0.name) }
    }
}
struct ChooseDesign: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "Car widget"
    @Parameter(title:"Design") var design: SavedDesign?
}
struct Reading: TimelineEntry {
    var date = Date()
    var car: Car
    var design: Design
    var available: Bool
    var demo: Bool
    var result = ""
}
struct Provider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> Reading {
        Reading(car:.sample,design:Design(),available:true,demo:true)
    }
    func snapshot(for configuration: ChooseDesign, in context: Context) async -> Reading {
        let designs = Store.designs
        let design = designs.first { $0.id == configuration.design?.id } ?? designs.first ?? Design()
        let available = Store.shared && !Store.session.isEmpty && (Store.demo || Store.token() != nil)
        return Reading(car:Store.cached,design:design,available:available,demo:Store.demo,result:Store.defaults.string(forKey:"result") ?? "")
    }
    func timeline(for configuration: ChooseDesign, in context: Context) async -> Timeline<Reading> {
        let session = Store.session
        var entry = await snapshot(for:configuration,in:context)
        if entry.available, let api = try? Store.api() {
            if let car = try? await api.read(), session == Store.session {
                entry.car = car
                Store.save(car,"reading")
            } else { entry.result = tr("Offline") }
        }
        if session != Store.session { entry = await snapshot(for:configuration,in:context) }
        return Timeline(entries:[entry],policy:.after(Date().addingTimeInterval(1800)))
    }
}
@main struct OverdriveWidgets: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind:"Overdrive",intent:ChooseDesign.self,provider:Provider()) { entry in
            WidgetContent(entry:entry)
        }
        .configurationDisplayName("Overdrive")
        .description("Car status and controls")
        .supportedFamilies([.systemSmall,.systemMedium,.systemLarge,.accessoryInline,.accessoryCircular,.accessoryRectangular])
        .contentMarginsDisabled()
    }
}
struct WidgetContent: View {
    @Environment(\.widgetFamily) var family
    let entry: Reading
    var body: some View {
        WidgetFace(design:entry.design,car:entry.car,family:family,available:entry.available,demo:entry.demo,result:entry.result)
            .containerBackground(for:.widget) { Color(rgb:entry.design.fill) }
            .privacySensitive()
    }
}
