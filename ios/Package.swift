// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "WaveDeck",
    platforms: [.iOS(.v16)],
    products: [
        // xtool turns this library into the app.
        .library(name: "WaveDeck", targets: ["WaveDeck"]),
    ],
    targets: [
        .target(name: "WaveDeck", path: "WaveDeck"),
    ]
)
