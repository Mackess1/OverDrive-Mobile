import SwiftUI
import AVFoundation
import UIKit

struct Connect: View {
    @EnvironmentObject var g: Garage
    @State private var address = ""
    @State private var backup = ""
    @State private var code = ""
    @State private var busy = false
    @State private var scan = false
    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Image(systemName:"car.side.fill").font(.largeTitle).foregroundStyle(g.accent)
                    Text("Enter the address and access code shown in your car.")
                }
                Section {
                    TextField("Car address",text:$address).keyboardType(.URL)
                    Button { scan = true } label: { Label("Scan QR code",systemImage:"qrcode.viewfinder") }
                    TextField("Backup address (optional)",text:$backup).keyboardType(.URL)
                    SecureField("Access code",text:$code)
                }.textInputAutocapitalization(.never).autocorrectionDisabled()
                Button {
                    busy = true
                    let secret = code
                    code = ""
                    Task {
                        defer { busy = false }
                        do {
                            let api = try API(address,backup)
                            let jwt = try await api.login(secret)
                            Store.clear()
                            try Store.put(jwt)
                            Store.defaults.set(api.bases[0],forKey:"address")
                            Store.defaults.set(api.bases.dropFirst().first,forKey:"backup")
                            Store.defaults.set(UUID().uuidString,forKey:"session")
                            g.connected = true
                        } catch { g.message = error.localizedDescription }
                    }
                } label: { if busy { ProgressView() } else { Text("Connect") } }
                .disabled(code.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || address.isEmpty)
                Button("Demo") { code = ""; g.demo() }
            }.disabled(busy).navigationTitle("Overdrive")
            .sheet(isPresented:$scan) {
                NavigationStack {
                    Scanner { value in
                        scan = false
                        if let value { address = value } else { g.message = tr("Camera unavailable") }
                    }.navigationTitle("Scan QR code").toolbar { Button("Cancel") { scan = false } }
                }
            }
        }
    }
}
struct Scanner: UIViewControllerRepresentable {
    let complete: (String?) -> Void
    func makeUIViewController(context: Context) -> Camera {
        let camera = Camera()
        camera.complete = complete
        return camera
    }
    func updateUIViewController(_ uiViewController: Camera, context: Context) {}
}
final class Camera: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    var complete: ((String?) -> Void)?
    let session = AVCaptureSession()
    let queue = DispatchQueue(label:"camera")
    lazy var preview = AVCaptureVideoPreviewLayer(session:session)
    override func viewDidLoad() {
        super.viewDidLoad()
        Task { [weak self] in
            let allowed = await AVCaptureDevice.requestAccess(for:.video)
            guard let self else { return }
            let output = AVCaptureMetadataOutput()
            guard allowed, let device = AVCaptureDevice.default(for:.video),
                  let input = try? AVCaptureDeviceInput(device:device), session.canAddInput(input) else { complete?(nil); return }
            session.addInput(input)
            guard session.canAddOutput(output) else { complete?(nil); return }
            session.addOutput(output)
            output.setMetadataObjectsDelegate(self,queue:.main)
            guard output.availableMetadataObjectTypes.contains(.qr) else { complete?(nil); return }
            output.metadataObjectTypes = [.qr]
            preview.videoGravity = .resizeAspectFill
            preview.frame = view.bounds
            view.layer.addSublayer(preview)
            queue.async { [session = self.session] in session.startRunning() }
        }
    }
    override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); preview.frame = view.bounds }
    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        queue.async { [session] in session.stopRunning() }
    }
    func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput metadataObjects: [AVMetadataObject], from connection: AVCaptureConnection) {
        if let value = (metadataObjects.first as? AVMetadataMachineReadableCodeObject)?.stringValue {
            complete?(value); complete = nil
        }
    }
}
