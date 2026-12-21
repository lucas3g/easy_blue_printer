import Foundation

public class StartAutoConnectUseCase {
    private let repository: BluetoothRepository

    public init(repository: BluetoothRepository) {
        self.repository = repository
    }

    public func execute(address: String) -> Bool {
        return repository.startAutoConnect(address: address)
    }
}
