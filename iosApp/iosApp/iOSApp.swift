import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        KoinIosKt.startKoinIos()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // Friends' taste cards: vancitydine://profile?p=...
                .onOpenURL { url in
                    _ = KoinIosKt.handleDeepLink(url: url.absoluteString)
                }
        }
    }
}
