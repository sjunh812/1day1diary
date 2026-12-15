import CoreGraphics
import CoreImage
import Foundation
import ImageIO
import UniformTypeIdentifiers

// 사용: mock_phone.swift out.png W H [capture cx cy width rotZ rotY rotX]...
// TABLET=1이면 iPad 비율(얇은 몸체, 버튼 없음)
let a = CommandLine.arguments
let out = a[1], CW = Int(a[2])!, CH = Int(a[3])!
let tablet = ProcessInfo.processInfo.environment["TABLET"] == "1"
let cut = tablet ? 48.0 : 170.0, trim = tablet ? 48.0 : 80.0, bz = tablet ? 64.0 : 30.0
let ro = tablet ? 150.0 : 216.0, ri = tablet ? 90.0 : 186.0, thick = tablet ? 0.03 : 0.09

func load(_ p: String) -> CGImage {
  let s = CGImageSourceCreateWithURL(URL(fileURLWithPath: p) as CFURL, nil)!
  return CGImageSourceCreateImageAtIndex(s, 0, nil)!
}
let cs = CGColorSpace(name: CGColorSpace.sRGB)!
func phone(_ cap: CGImage) -> CGImage {
  let sw = Double(cap.width), sh = Double(cap.height) - trim
  let W = sw + 2 * bz, H = sh + 2 * bz
  let c = CGContext(data: nil, width: Int(W), height: Int(H), bitsPerComponent: 8, bytesPerRow: 0, space: cs, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
  // 몸체: 가장자리는 깎인 면처럼 살짝 어둡게, 안쪽은 옅은 그러데이션
  c.addPath(CGPath(roundedRect: CGRect(x: 0, y: 0, width: W, height: H), cornerWidth: ro, cornerHeight: ro, transform: nil))
  c.setFillColor(CGColor(srgbRed: 0.90, green: 0.90, blue: 0.91, alpha: 1)); c.fillPath()
  c.saveGState()
  c.addPath(CGPath(roundedRect: CGRect(x: 7, y: 7, width: W - 14, height: H - 14), cornerWidth: ro - 7, cornerHeight: ro - 7, transform: nil)); c.clip()
  let gr = CGGradient(colorsSpace: cs, colors: [CGColor(srgbRed: 1, green: 1, blue: 1, alpha: 1), CGColor(srgbRed: 0.955, green: 0.955, blue: 0.965, alpha: 1)] as CFArray, locations: [0, 1])!
  c.drawLinearGradient(gr, start: CGPoint(x: 0, y: H), end: CGPoint(x: W, y: 0), options: [])
  c.restoreGState()
  c.saveGState()
  c.addPath(CGPath(roundedRect: CGRect(x: bz, y: bz, width: sw, height: sh), cornerWidth: ri, cornerHeight: ri, transform: nil)); c.clip()
  c.draw(cap, in: CGRect(x: bz, y: bz, width: sw, height: sh + trim))
  // 상태바 자리는 바로 아래 바탕색으로 덮음
  let px = c.data!.assumingMemoryBound(to: UInt8.self), row = c.bytesPerRow
  let sy = Int(bz + cut - trim + 8), sx = Int(bz + 24)
  let o = sy * row + sx * 4
  c.setFillColor(CGColor(srgbRed: Double(px[o]) / 255, green: Double(px[o + 1]) / 255, blue: Double(px[o + 2]) / 255, alpha: 1))
  c.fill(CGRect(x: bz, y: bz + sh - (cut - trim), width: sw, height: cut - trim))
  // 화면 안쪽 가장자리 그림자
  let hole = CGMutablePath(); hole.addRect(CGRect(x: -200, y: -200, width: W + 400, height: H + 400))
  hole.addPath(CGPath(roundedRect: CGRect(x: bz, y: bz, width: sw, height: sh), cornerWidth: ri, cornerHeight: ri, transform: nil))
  c.setShadow(offset: .zero, blur: 22, color: CGColor(srgbRed: 0, green: 0, blue: 0, alpha: 0.16))
  c.addPath(hole); c.setFillColor(CGColor(srgbRed: 1, green: 1, blue: 1, alpha: 1)); c.fillPath(using: .evenOdd)
  c.restoreGState()
  return c.makeImage()!
}
func slab(_ w: Int, _ h: Int, _ g: Double) -> CGImage {
  let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: 0, space: cs, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
  c.addPath(CGPath(roundedRect: CGRect(x: 0, y: 0, width: w, height: h), cornerWidth: ro, cornerHeight: ro, transform: nil))
  c.setFillColor(CGColor(srgbRed: g, green: g, blue: g, alpha: 1)); c.fillPath()
  return c.makeImage()!
}
let canvas = CGContext(data: nil, width: CW, height: CH, bitsPerComponent: 8, bytesPerRow: 0, space: cs, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
let ci = CIContext()
var i = 4
while i + 6 < a.count {
  let img = phone(load(a[i]))
  let cx = Double(a[i+1])!, cy = Double(a[i+2])!, w = Double(a[i+3])!
  let rz = Double(a[i+4])! * .pi / 180, ry = Double(a[i+5])! * .pi / 180, rx = Double(a[i+6])! * .pi / 180
  i += 7
  let s = w / Double(img.width), hw = Double(img.width) * s / 2, hh = Double(img.height) * s / 2, f = 3200.0
  // 화면 좌표(y 아래로)에서 모서리를 3D로 돌려 투영
  func proj(_ x: Double, _ y: Double, _ z: Double = 0) -> CGPoint {
    var X = x, Y = y, Z = z
    (X, Z) = (X * cos(ry) + Z * sin(ry), -X * sin(ry) + Z * cos(ry))
    (Y, Z) = (Y * cos(rx) - Z * sin(rx), Y * sin(rx) + Z * cos(rx))
    (X, Y) = (X * cos(rz) - Y * sin(rz), X * sin(rz) + Y * cos(rz))
    let k = f / (f + Z)
    return CGPoint(x: cx + X * k, y: Double(CH) - (cy + Y * k))  // CI는 y 위로
  }
  func warp(_ im: CGImage, _ z: Double) -> (CGImage, CGRect) {
    let p = CIFilter(name: "CIPerspectiveTransform")!
    p.setValue(CIImage(cgImage: im), forKey: kCIInputImageKey)
    p.setValue(CIVector(cgPoint: proj(-hw, -hh, z)), forKey: "inputTopLeft"); p.setValue(CIVector(cgPoint: proj(hw, -hh, z)), forKey: "inputTopRight")
    p.setValue(CIVector(cgPoint: proj(-hw, hh, z)), forKey: "inputBottomLeft"); p.setValue(CIVector(cgPoint: proj(hw, hh, z)), forKey: "inputBottomRight")
    let o = p.outputImage!
    return (ci.createCGImage(o, from: o.extent)!, o.extent)
  }
  // 옆면: 몸체를 뒤로 조금씩 밀어 겹침, 뒤로 갈수록 어둡게
  let depth = w * thick, steps = 36
  for k in stride(from: steps, through: 1, by: -1) {
    let t = Double(k) / Double(steps)
    let (im, r) = warp(slab(img.width, img.height, 0.90 - 0.16 * t), depth * t)
    canvas.saveGState()
    if k == steps { canvas.setShadow(offset: CGSize(width: 0, height: -70), blur: 140, color: CGColor(srgbRed: 0, green: 0, blue: 0, alpha: 0.35)) }
    canvas.draw(im, in: r)
    canvas.restoreGState()
  }
  // 보이는 옆면 버튼: 둥근 캡슐이 살짝 튀어나옴
  let side = ry < 0 ? -hw : hw, dir = ry < 0 ? -1.0 : 1.0
  let btns: [(Double, Double)] = tablet ? [] : ry < 0 ? [(0.24, 0.305), (0.325, 0.39)] : [(0.27, 0.36)]
  func capsule(_ off: Double, _ y0: Double, _ y1: Double, _ z0: Double, _ z1: Double) -> CGPath {
    let r = (z1 - z0) / 2, path = CGMutablePath(), n = 24
    var pts: [CGPoint] = []
    let c = (z0 + z1) / 2, x = side + dir * off
    for i in 0...n { let t = Double.pi * Double(i) / Double(n); pts.append(proj(x, y0 + r - r * sin(t), c + r * cos(t))) }
    for i in 0...n { let t = Double.pi * Double(i) / Double(n); pts.append(proj(x, y1 - r + r * sin(t), c - r * cos(t))) }
    path.addLines(between: pts); path.closeSubpath(); return path
  }
  for (a0, a1) in btns {
    let y0 = -hh + 2 * hh * a0, y1 = -hh + 2 * hh * a1, z0 = depth * 0.28, z1 = depth * 0.72
    for k in 0..<6 {
      canvas.addPath(capsule(Double(k), y0, y1, z0, z1))
      canvas.setFillColor(CGColor(srgbRed: 0.72, green: 0.72, blue: 0.73, alpha: 1)); canvas.fillPath()
    }
    canvas.addPath(capsule(6, y0, y1, z0, z1))
    canvas.setFillColor(CGColor(srgbRed: 0.88, green: 0.88, blue: 0.89, alpha: 1)); canvas.fillPath()
  }
  let (front, fr) = warp(img, 0)
  canvas.draw(front, in: fr)
}
let d = CGImageDestinationCreateWithURL(URL(fileURLWithPath: out) as CFURL, UTType.png.identifier as CFString, 1, nil)!
CGImageDestinationAddImage(d, canvas.makeImage()!, nil); CGImageDestinationFinalize(d)
