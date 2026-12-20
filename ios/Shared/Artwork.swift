import SwiftUI
import UIKit

extension Color {
    init(rgb: Int) {
        self.init(red: Double((rgb >> 16) & 255) / 255, green: Double((rgb >> 8) & 255) / 255, blue: Double(rgb & 255) / 255)
    }
    var rgb: Int {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        UIColor(self).getRed(&r, green: &g, blue: &b, alpha: &a)
        return Int(r * 255) * 65536 + Int(g * 255) * 256 + Int(b * 255)
    }
}

struct VehicleArt: View {
    var top = false
    var photo: Data?
    var tint = Color.cyan
    var body: some View {
        Group {
            if !top, let photo, let image = UIImage(data: photo) {
                Image(uiImage: image).resizable().scaledToFit()
            } else {
                Canvas { ctx, size in
                    let w: CGFloat = top ? 180 : 320, h: CGFloat = top ? 330 : 165
                    let scale = min(size.width / w, size.height / h)
                    ctx.translateBy(x: (size.width - w * scale) / 2, y: (size.height - h * scale) / 2)
                    ctx.scaleBy(x: scale, y: scale)
                    let dark = Color(rgb: 0x080D13), steel = Color(rgb: 0x536370)
                    func panel(_ x: CGFloat,_ y: CGFloat,_ width: CGFloat,_ height: CGFloat,_ radius: CGFloat,_ color: Color) {
                        let p = Path(roundedRect: CGRect(x:x,y:y,width:width,height:height), cornerRadius: radius)
                        ctx.fill(p,with:.color(color))
                        ctx.stroke(p,with:.color(.white.opacity(0.23)),lineWidth:1)
                    }
                    if top {
                        for x: CGFloat in [10,151] {
                            for y: CGFloat in [53,230] { panel(x,y,19,48,6,dark) }
                        }
                        let shell = Path(roundedRect: CGRect(x:17,y:4,width:146,height:320),cornerRadius:57)
                        ctx.fill(shell,with:.linearGradient(Gradient(colors:[steel,dark,steel,dark,steel]),startPoint:.zero,endPoint:CGPoint(x:180,y:0)))
                        ctx.stroke(shell,with:.color(tint.opacity(0.75)),lineWidth:2)
                        panel(28,33,124,267,44,dark)
                        panel(35,40,110,51,22,steel.opacity(0.55))
                        for x: CGFloat in [34,100] {
                            panel(x,98,46,83,14,steel)
                            panel(x+4,103,38,49,12,dark)
                            panel(x+10,158,26,16,7,dark)
                        }
                        panel(83,110,14,89,6,steel)
                        panel(34,211,112,54,16,steel)
                        for x: CGFloat in [39,75,111] { panel(x,216,30,41,8,dark) }
                        panel(50,277,80,14,7,tint.opacity(0.3))
                    } else {
                        ctx.fill(Path(ellipseIn:CGRect(x:12,y:135,width:296,height:24)),with:.color(.black.opacity(0.65)))
                        for x: CGFloat in [36,248] { panel(x,101,36,52,10,dark) }
                        var half = Path()
                        half.move(to:CGPoint(x:160,y:12))
                        half.addCurve(to:CGPoint(x:66,y:57),control1:CGPoint(x:90,y:12),control2:CGPoint(x:100,y:18))
                        half.addCurve(to:CGPoint(x:32,y:125),control1:CGPoint(x:32,y:66),control2:CGPoint(x:26,y:75))
                        half.addQuadCurve(to:CGPoint(x:160,y:142),control:CGPoint(x:38,y:144))
                        for side in 0..<2 {
                            var g = ctx
                            if side == 1 { g.translateBy(x:320,y:0); g.scaleBy(x:-1,y:1) }
                            g.fill(half,with:.linearGradient(Gradient(colors:[.white,steel,dark,steel,.black,steel]),startPoint:CGPoint(x:0,y:10),endPoint:CGPoint(x:0,y:145)))
                            g.stroke(half,with:.color(tint),lineWidth:1.6)
                            var glass = Path()
                            glass.move(to:CGPoint(x:160,y:18))
                            glass.addQuadCurve(to:CGPoint(x:77,y:56),control:CGPoint(x:100,y:15))
                            glass.addLine(to:CGPoint(x:160,y:52))
                            g.fill(glass,with:.linearGradient(Gradient(colors:[steel,dark]),startPoint:CGPoint(x:0,y:16),endPoint:CGPoint(x:0,y:48)))
                            var led = Path()
                            led.move(to:CGPoint(x:40,y:80))
                            led.addLines([CGPoint(x:53,y:92),CGPoint(x:123,y:99),CGPoint(x:160,y:99)])
                            g.stroke(led,with:.color(tint),lineWidth:5)
                            g.stroke(led,with:.color(.white),lineWidth:1.5)
                        }
                        panel(80,111,160,20,9,dark)
                        panel(147,83,26,6,3,.white)
                    }
                }
            }
        }.accessibilityHidden(true)
    }
}
