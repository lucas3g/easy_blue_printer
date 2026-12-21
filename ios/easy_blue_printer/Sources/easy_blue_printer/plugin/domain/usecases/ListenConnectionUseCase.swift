import Foundation

public class ListenConnectionUseCase {
    private let repository: BluetoothRepository

    public init(repository: BluetoothRepository) {
        self.repository = repository
    }

    public func execute(listener: ((Bool) -> Void)?) {
        repository.setConnectionListener(listener)
    }
}
