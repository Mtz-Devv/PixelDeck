// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "PixelDeckAgent",
    platforms: [
        .macOS(.v14)
    ],
    products: [
        .executable(
            name: "PixelDeckAgent",
            targets: ["PixelDeckAgent"]
        )
    ],
    targets: [
        .executableTarget(
            name: "PixelDeckAgent",
            path: "Sources/PixelDeckAgent",
            linkerSettings: [
                .linkedFramework("AppKit"),
                .linkedFramework("SwiftUI"),
                .linkedFramework("Network"),
                .linkedFramework("IOKit"),
                .linkedFramework("ApplicationServices"),
                .linkedFramework("Security"),
                .linkedFramework("CoreAudio"),
                .linkedFramework("ServiceManagement"),
                .linkedFramework("CryptoKit")
            ]
        ),
        .testTarget(
            name: "PixelDeckAgentTests",
            dependencies: ["PixelDeckAgent"],
            path: "Tests/PixelDeckAgentTests"
        )
    ]
)
