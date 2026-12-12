// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "ArclightPlayer",
    platforms: [.iOS(.v17)],
    products: [
        .library(name: "ArclightPlayer", targets: ["ArclightPlayer"]),
    ],
    targets: [
        .binaryTarget(name: "libavutil", path: "Frameworks/libavutil.xcframework"),
        .binaryTarget(name: "libswresample", path: "Frameworks/libswresample.xcframework"),
        .binaryTarget(name: "libavcodec", path: "Frameworks/libavcodec.xcframework"),
        .binaryTarget(name: "libavformat", path: "Frameworks/libavformat.xcframework"),
        .binaryTarget(name: "libdovi", path: "Frameworks/libdovi.xcframework"),
        .target(
            name: "CFFmpeg",
            dependencies: ["libavutil", "libswresample", "libavcodec", "libavformat", "libdovi"]
        ),
        .target(
            name: "ArclightPlayer",
            dependencies: ["CFFmpeg"],
            swiftSettings: [.swiftLanguageMode(.v5)]
        ),
    ]
)
