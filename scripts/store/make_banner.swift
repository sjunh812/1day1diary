// 가로 그림: Play 그래픽 이미지(1024×500), App Store 헤더(3840×1646)
// 스크린샷 첫 장과 같은 짙은 보라 바탕, 문구, 기울인 폰 두 대
// 쓰는 법: swift scripts/store/make_banner.swift <그림 폴더> <결과 PNG> <ko|en|ja|zh-Hant|zh-Hans|es|pt|de|fr> <feature|header> [guide]
// 그림 폴더에는 기울인 폰을 미리 그린 투명 그림 feature-phones.png(4096×2000), header-phones.png(3840×1646)가 있어야 함
import AppKit
import CoreText

let args = CommandLine.arguments
_ = NSApplication.shared
let folder = args[1], output = args[2], lang = args[3], mode = args[4]
let guide = args.count > 5 && args[5] == "guide"
let root = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
for file in ["pretendard_regular.ttf", "pretendard_bold.ttf"] {
    CTFontManagerRegisterFontsForURL(root.appendingPathComponent("shared/core/designsystem/src/commonMain/composeResources/font/\(file)") as CFURL, .process, nil)
}

struct Layout {
    let size: CGSize
    // 제목 크기. 나머지는 첫 장과 같은 비율(제목 36/46, 설명 17/24)
    let title: CGFloat
    // 글 왼쪽 자리. 없으면 가로 가운데
    let left: CGFloat?
}

let layout = [
    "feature": Layout(size: CGSize(width: 1024, height: 500), title: 40, left: 60),
    "header": Layout(size: CGSize(width: 3840, height: 1646), title: 138, left: nil),
][mode]!
let W = layout.size.width, H = layout.size.height

func color(_ hex: UInt32) -> NSColor {
    NSColor(srgbRed: CGFloat((hex >> 16) & 255) / 255, green: CGFloat((hex >> 8) & 255) / 255, blue: CGFloat(hex & 255) / 255, alpha: 1)
}

// 스크린샷 첫 장의 문구. 둘째 줄만 연보라
let copy: [String: (String, String)] = [
    "ko": ("쓸 말이 없는 날도\n가볍게 써지는 일기장", "기분 하나만 골라도 오늘 일기가 저장돼요"),
    "en": ("Nothing to say?\nJust pick a mood", "That's enough to save today's entry"),
    "ja": ("書くことがない日も\n気軽に書ける日記帳", "気分を選ぶだけで今日の日記を保存できます"),
    "zh-Hant": ("沒什麼好寫的日子\n也能輕鬆寫日記", "只要選個心情，就能存下今天的日記"),
    "zh-Hans": ("没什么可写的日子\n也能轻松写日记", "只要选个心情，就能保存今天的日记"),
    "es": ("¿Nada que escribir?\nElige cómo te sientes", "Con eso ya guardas tu entrada de hoy"),
    "pt": ("Nada para contar?\nEscolha seu humor", "Só isso já salva o registro de hoje"),
    "de": ("Nichts zu erzählen?\nWähl eine Stimmung", "Schon ist dein Eintrag gespeichert"),
    "fr": ("Rien à écrire ?\nUne humeur suffit", "Choisissez-la, et c’est enregistré"),
]
let fonts = [
    "ja": ("HiraginoSans-W7", "HiraginoSans-W4"),
    "zh-Hant": ("PingFangTC-Semibold", "PingFangTC-Regular"),
    "zh-Hans": ("PingFangSC-Semibold", "PingFangSC-Regular"),
][lang] ?? ("Pretendard-Bold", "Pretendard-Regular")

let ctx = CGContext(data: nil, width: Int(W), height: Int(H), bitsPerComponent: 8, bytesPerRow: 0,
                    space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
NSGraphicsContext.current = NSGraphicsContext(cgContext: ctx, flipped: false)
NSGraphicsContext.current!.imageInterpolation = .high
color(0x2C2554).setFill()
NSRect(x: 0, y: 0, width: W, height: H).fill()
NSImage(contentsOfFile: "\(folder)/\(mode)-phones.png")!.draw(in: NSRect(x: 0, y: 0, width: W, height: H))

func draw(_ text: String, _ name: String, _ size: CGFloat, _ height: CGFloat, _ c: NSColor, top: CGFloat) {
    let font = NSFont(name: name, size: size)!
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: [.font: font, .foregroundColor: c, .kern: -0.02 * size]))
    let x = layout.left ?? (W - CTLineGetTypographicBounds(line, nil, nil, nil)) / 2
    ctx.textPosition = CGPoint(x: x, y: H - top - (height + font.ascender + font.descender) / 2)
    CTLineDraw(line, ctx)
}

let k = layout.title / 36
let (title, desc) = copy[lang]!
let rows = title.components(separatedBy: "\n")
let top = (H - (46 * 2 + 14 + 24) * k) / 2
draw(rows[0], fonts.0, 36 * k, 46 * k, .white, top: top)
draw(rows[1], fonts.0, 36 * k, 46 * k, color(0xC4B8FF), top: top + 46 * k)
draw(desc, fonts.1, 17 * k, 24 * k, color(0xD9D4ED), top: top + (92 + 14) * k)

// 헤더의 글 안전 영역(1646×661, 가운데)
if guide && mode == "header" {
    NSColor.red.setStroke()
    let p = NSBezierPath(rect: NSRect(x: 1097, y: H - 493 - 661, width: 1646, height: 661)); p.lineWidth = 6; p.stroke()
}
NSGraphicsContext.current = nil
let rep = NSBitmapImageRep(cgImage: ctx.makeImage()!)
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: output))
print("\(lang) \(mode)")
