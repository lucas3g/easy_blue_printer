import 'dart:typed_data';

import 'package:easy_blue_printer/domain/entities/bluetooth_device.dart';
import 'package:easy_blue_printer/domain/entities/paper_config.dart';
import 'package:easy_blue_printer/domain/enums/font_size.dart';
import 'package:easy_blue_printer/domain/enums/text_align.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

import 'easy_blue_printer_method_channel.dart';

abstract class EasyBluePrinterPlatform extends PlatformInterface {
  /// Constructs a EasyBluePrinterPlatform.
  EasyBluePrinterPlatform() : super(token: _token);

  static final Object _token = Object();

  static EasyBluePrinterPlatform _instance = MethodChannelEasyBluePrinter();

  /// The default instance of [EasyBluePrinterPlatform] to use.
  ///
  /// Defaults to [MethodChannelEasyBluePrinter].
  static EasyBluePrinterPlatform get instance => _instance;

  /// Platform-specific implementations should set this with their own
  /// platform-specific class that extends [EasyBluePrinterPlatform] when
  /// they register themselves.
  static set instance(EasyBluePrinterPlatform instance) {
    PlatformInterface.verifyToken(instance, _token);
    _instance = instance;
  }

  Future<List<BluetoothDevice>> getPairedDevices();

  Future<bool> connectToDevice(BluetoothDevice device);

  Future<bool> disconnectFromDevice();

  /// Connection changes nobody asked for: `false` when the printer drops,
  /// `true` when the system connects to the one given to [startAutoConnect].
  Stream<bool> get connectionChanges => throw UnimplementedError('connectionChanges has not been implemented.');

  /// Asks the system to connect to [device] whenever it becomes available.
  /// Resolves to `false` when the caller has to retry by itself.
  Future<bool> startAutoConnect(BluetoothDevice device) =>
      throw UnimplementedError('startAutoConnect() has not been implemented.');

  Future<bool> printData({required String data, required FS fontSize, required TA textAlign, required bool bold});

  Future<void> printEmptyLine({required int callTimes});

  Future<bool> isConnected();

  Future<bool> printImage({required Uint8List bytes, required TA textAlign});

  Future<void> requestBluetoothPermissions();

  Future<void> configurePrinter(PaperConfig config);

  Future<void> commitPrint();
}
