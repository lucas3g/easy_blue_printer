import 'package:easy_blue_printer/domain/entities/bluetooth_device.dart';
import 'package:easy_blue_printer/easy_blue_printer_method_channel.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  final messenger = TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
  final device = BluetoothDevice(name: 'MTP-II', address: '5B1E8C2A');

  late MethodChannelEasyBluePrinter platform;
  late List<MethodCall> calls;
  Object? answer;

  setUp(() {
    platform = MethodChannelEasyBluePrinter();
    calls = [];
    answer = null;
    messenger.setMockMethodCallHandler(platform.methodChannel, (call) async {
      calls.add(call);
      return answer;
    });
  });

  tearDown(() {
    messenger.setMockMethodCallHandler(platform.methodChannel, null);
    messenger.setMockStreamHandler(platform.connectionChannel, null);
  });

  test('startAutoConnect manda o endereço e devolve se o sistema assumiu', () async {
    answer = true;
    expect(await platform.startAutoConnect(device), isTrue);
    expect(calls.single.method, 'startAutoConnect');
    expect(calls.single.arguments, {'address': '5B1E8C2A'});

    answer = false;
    expect(await platform.startAutoConnect(device), isFalse);
  });

  test('connectionChanges entrega quedas e reconexões a todos os ouvintes', () async {
    messenger.setMockStreamHandler(
      platform.connectionChannel,
      MockStreamHandler.inline(
        onListen: (_, events) => events
          ..success(false)
          ..success(true)
          ..endOfStream(),
      ),
    );

    final first = platform.connectionChanges.toList();
    final second = platform.connectionChanges.toList();

    expect(await first, [false, true]);
    expect(await second, [false, true]);
  });

  test('commitPrint lança quando o nativo diz que não enviou', () async {
    answer = false;
    await expectLater(
      platform.commitPrint(),
      throwsA(isA<PlatformException>().having((e) => e.code, 'code', 'PRINT_ERROR')),
    );

    answer = true;
    await platform.commitPrint();
  });
}
