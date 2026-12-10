// PNG에서 알파를 빼고 RGB로 다시 쓴다. App Store 아이콘은 알파가 있으면 거절된다.
// swift scripts/icon/flatten_png.swift <입력.png> <출력.png>
import AppKit

let args = CommandLine.arguments
guard args.count == 3,
      let image = NSImage(contentsOfFile: args[1]),
      let source = image.cgImage(forProposedRect: nil, context: nil, hints: nil) else {
    fatalError("usage: flatten_png.swift <in.png> <out.png>")
}
let width = source.width, height = source.height
let space = CGColorSpace(name: CGColorSpace.sRGB)!
guard let context = CGContext(
    data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0, space: space,
    bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
) else { fatalError("context") }
context.setFillColor(CGColor(red: 1, green: 1, blue: 1, alpha: 1))
context.fill(CGRect(x: 0, y: 0, width: width, height: height))
context.draw(source, in: CGRect(x: 0, y: 0, width: width, height: height))
let url = URL(fileURLWithPath: args[2]) as CFURL
guard let flat = context.makeImage(),
      let dest = CGImageDestinationCreateWithURL(url, "public.png" as CFString, 1, nil) else { fatalError("write") }
CGImageDestinationAddImage(dest, flat, nil)
guard CGImageDestinationFinalize(dest) else { fatalError("finalize") }
