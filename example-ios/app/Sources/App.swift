// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import MochiDemo
import UIKit

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {}

final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        guard let scene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: scene)
        window.rootViewController = Main_iosKt.MainViewController()
        window.makeKeyAndVisible()
        self.window = window
    }
}
