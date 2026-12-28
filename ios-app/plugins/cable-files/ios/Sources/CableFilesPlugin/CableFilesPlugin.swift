import Capacitor
import Foundation
import UIKit

/// The web view can't download files, so exports go through the share sheet (Save to Files, AirDrop, mail).
@objc(CableFilesPlugin)
public class CableFilesPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "CableFilesPlugin"
    public let jsName = "CableFiles"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "save", returnType: CAPPluginReturnPromise)
    ]

    @objc func save(_ call: CAPPluginCall) {
        guard let name = call.getString("name"), let text = call.getString("text") else {
            call.reject("name and text are required")
            return
        }
        let file = FileManager.default.temporaryDirectory.appendingPathComponent((name as NSString).lastPathComponent)
        do {
            try text.write(to: file, atomically: true, encoding: .utf8)
        } catch {
            call.reject("Could not write the file", nil, error)
            return
        }

        DispatchQueue.main.async { [weak self] in
            guard let presenter = self?.bridge?.viewController, presenter.presentedViewController == nil else {
                call.reject("Another screen is open")
                return
            }
            let sheet = UIActivityViewController(activityItems: [file], applicationActivities: nil)
            sheet.completionWithItemsHandler = { _, completed, _, error in
                if let error = error {
                    call.reject("Could not save the file", nil, error)
                } else {
                    call.resolve(["saved": completed])
                }
            }
            // An iPad shows the sheet as a popover, which needs an anchor.
            if let popover = sheet.popoverPresentationController, let view = presenter.view {
                popover.sourceView = view
                popover.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.midY, width: 0, height: 0)
                popover.permittedArrowDirections = []
            }
            presenter.present(sheet, animated: true)
        }
    }
}
