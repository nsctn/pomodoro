import Foundation
import StoreKit
import UIKit

/// Zero-dependency helper providing system share text and App Store review/rating actions.
enum StoreActionHelper {
    /// Update this URL with the real App Store numeric ID once published on App Store Connect.
    static let appStoreWebUrlString = "https://apps.apple.com/app/domateis"

    static var appStoreWebURL: URL {
        URL(string: appStoreWebUrlString)!
    }

    static var shareMessage: String {
        String(format: NSLocalizedString("share_app_text", comment: ""), appStoreWebUrlString)
    }

    @MainActor
    static func shareApp() {
        let activityVC = UIActivityViewController(
            activityItems: [shareMessage],
            applicationActivities: nil
        )
        guard let topVC = topViewController() else { return }
        if let popover = activityVC.popoverPresentationController {
            popover.sourceView = topVC.view
            popover.sourceRect = CGRect(
                x: topVC.view.bounds.midX,
                y: topVC.view.bounds.midY,
                width: 0,
                height: 0
            )
            popover.permittedArrowDirections = []
        }
        topVC.present(activityVC, animated: true)
    }

    @MainActor
    static func requestAppRating() {
        if let windowScene = activeWindowScene() {
            if #available(iOS 18.0, *) {
                AppStore.requestReview(in: windowScene)
            } else {
                SKStoreReviewController.requestReview(in: windowScene)
            }
            return
        }

        UIApplication.shared.open(appStoreWebURL) { success in
            if !success {
                // Handled gracefully without crashing when App Store is unavailable (e.g. simulator).
            }
        }
    }

    @MainActor
    private static func activeWindowScene() -> UIWindowScene? {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
    }

    @MainActor
    private static func topViewController() -> UIViewController? {
        guard let scene = activeWindowScene(),
              let root = scene.windows.first(where: \.isKeyWindow)?.rootViewController else {
            return nil
        }
        var current = root
        while let presented = current.presentedViewController {
            current = presented
        }
        return current
    }
}
