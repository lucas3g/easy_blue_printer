import Foundation

public protocol BluetoothRepository {
    func scanDevices(completion: @escaping (Result<[BluetoothDeviceEntity], BluetoothScanError>) -> Void)
    func connectToDevice(address: String) -> Bool
    func startAutoConnect(address: String) -> Bool
    func setConnectionListener(_ listener: ((Bool) -> Void)?)
    func disconnectFromDevice() -> Bool
    func printData(data: String, size: Int, align: Int, bold: Bool) -> Bool
    func printEmptyLine(callTimes: Int) -> Bool
    func isConnected() -> Bool
    func printImage(data: Data, align: Int) -> Bool
    func configurePrinter(paperWidth: Int, heatingTime: Int?, linesPerSecond: Int?)
    func commitPrint() -> Bool
}
