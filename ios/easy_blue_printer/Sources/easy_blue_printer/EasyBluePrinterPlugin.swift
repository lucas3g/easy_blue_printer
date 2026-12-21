import Flutter
import UIKit

public class EasyBluePrinterPlugin: NSObject, FlutterPlugin, FlutterStreamHandler {

    private let printQueue = DispatchQueue(label: "com.maktubcompany.easy_blue_printer.print")

    public static func register(with registrar: FlutterPluginRegistrar) {
        let channel = FlutterMethodChannel(name: "easy_blue_printer", binaryMessenger: registrar.messenger())
        let instance = EasyBluePrinterPlugin()
        registrar.addMethodCallDelegate(instance, channel: channel)

        let connection = FlutterEventChannel(
            name: "easy_blue_printer/connection",
            binaryMessenger: registrar.messenger()
        )
        connection.setStreamHandler(instance)
    }

    public func onListen(withArguments arguments: Any?, eventSink events: @escaping FlutterEventSink) -> FlutterError? {
        AppModule.listenConnectionUseCase.execute(listener: { connected in
            DispatchQueue.main.async { events(connected) }
        })
        return nil
    }

    public func onCancel(withArguments arguments: Any?) -> FlutterError? {
        AppModule.listenConnectionUseCase.execute(listener: nil)
        return nil
    }

    public func handle(_ call: FlutterMethodCall, result: @escaping FlutterResult) {
        switch call.method {
        case "getPairedDevices":
            AppModule.scanDevicesUseCase.execute { outcome in
                DispatchQueue.main.async {
                    switch outcome {
                    case .success(let devices):
                        result(devices.map { "\($0.name) (\($0.address))" })
                    case .failure:
                        // Mesmo código do Android, para o app tratar os dois iguais.
                        result(FlutterError(code: "PERMISSION_DENIED", message: "Bluetooth permission was denied", details: nil))
                    }
                }
            }

        case "connectToDevice":
            if let address = call.arguments as? [String: Any], let deviceAddress = address["address"] as? String {
                DispatchQueue.global().async {
                    let success = AppModule.connectDeviceUseCase.execute(address: deviceAddress)
                    DispatchQueue.main.async {
                        result(success)
                    }
                }
            } else {
                result(FlutterError(code: "400", message: "Invalid arguments", details: nil))
            }

        case "startAutoConnect":
            if let args = call.arguments as? [String: Any], let address = args["address"] as? String {
                DispatchQueue.global().async {
                    let waiting = AppModule.startAutoConnectUseCase.execute(address: address)
                    DispatchQueue.main.async {
                        result(waiting)
                    }
                }
            } else {
                result(FlutterError(code: "400", message: "Invalid arguments", details: nil))
            }

        case "printData":
            if let args = call.arguments as? [String: Any],
               let data = args["data"] as? String,
               let fontSize = args["fontSize"] as? Int,
               let textAlign = args["textAlign"] as? Int,
               let bold = args["bold"] as? Bool {
                printQueue.async {
                    let success = AppModule.printUseCase.execute(data: data, size: fontSize, align: textAlign, bold: bold)
                    DispatchQueue.main.async {
                        result(success)
                    }
                }
            } else {
                result(FlutterError(code: "400", message: "Invalid arguments", details: nil))
            }

        case "printEmptyLine":
            if let args = call.arguments as? [String: Any], let callTimes = args["callTimes"] as? Int {
                printQueue.async {
                    let success = AppModule.feedLineUseCase.execute(callTimes: callTimes)
                    DispatchQueue.main.async {
                        result(success)
                    }
                }
            } else {
                result(FlutterError(code: "400", message: "Invalid arguments", details: nil))
            }

        case "disconnectFromDevice":
            DispatchQueue.global().async {
                let success = AppModule.disconnectDeviceUseCase.execute()
                DispatchQueue.main.async {
                    result(success)
                }
            }

        case "isConnected":
            let connected = AppModule.isConnectedUseCase.execute()
            result(connected)

        case "printImage":
            if let args = call.arguments as? [String: Any],
               let data = args["data"] as? FlutterStandardTypedData,
               let textAlign = args["textAlign"] as? Int {
                printQueue.async {
                    let success = AppModule.printImageUseCase.execute(data: data.data, align: textAlign)
                    DispatchQueue.main.async {
                        result(success)
                    }
                }
            } else {
                result(FlutterError(code: "400", message: "Invalid arguments", details: nil))
            }

        case "configurePrinter":
            if let args = call.arguments as? [String: Any], let paperWidth = args["paperWidth"] as? Int {
                // Na fila de impressão porque escreve no mesmo buffer que o
                // `commitPrint` esvazia — da thread principal, as duas coisas
                // podiam mexer nele ao mesmo tempo.
                printQueue.async {
                    AppModule.configurePrinterUseCase.execute(
                        paperWidth: paperWidth,
                        heatingTime: args["heatingTime"] as? Int,
                        linesPerSecond: args["linesPerSecond"] as? Int
                    )
                    DispatchQueue.main.async {
                        result(nil)
                    }
                }
            } else {
                result(FlutterError(code: "400", message: "paperWidth is required", details: nil))
            }

        case "commitPrint":
            printQueue.async {
                let success = AppModule.commitPrintUseCase.execute()
                DispatchQueue.main.async {
                    result(success)
                }
            }

        case "requestBluetoothPermissions":
            result("Permissions are handled via Info.plist on iOS")

        default:
            result(FlutterMethodNotImplemented)
        }
    }
}
