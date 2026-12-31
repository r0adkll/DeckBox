import SwiftUI
import app_ios

class AppDelegate: UIResponder, UIApplicationDelegate {
    lazy var applicationComponent: IosApplicationComponent = IosApplicationComponentKt.createIosApplicationComponent()

    func application(
        _: UIApplication,
        didFinishLaunchingWithOptions _: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
//        if !(FirebaseOptions.defaultOptions()?.apiKey?.isEmpty ?? true) {
//            FirebaseApp.configure()
//        }
        applicationComponent.initializers.initialize()
        return true
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate

	var body: some Scene {
		WindowGroup {
			let uiComponent = HomeUiControllerComponentKt.createHomeUiControllerComponent()
            ContentView(component: uiComponent)
		}
	}
}
