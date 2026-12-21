import 'package:easy_blue_printer/domain/entities/bluetooth_device.dart';
import 'package:easy_blue_printer/domain/entities/paper_config.dart';
import 'package:easy_blue_printer/domain/enums/font_size.dart';
import 'package:easy_blue_printer/domain/enums/text_align.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'easy_blue_printer_platform_interface.dart';

/// An implementation of [EasyBluePrinterPlatform] that uses method channels.
class MethodChannelEasyBluePrinter extends EasyBluePrinterPlatform {
  @visibleForTesting
  final methodChannel = const MethodChannel('easy_blue_printer');

  @visibleForTesting
  final connectionChannel = const EventChannel('easy_blue_printer/connection');

  /// Um stream só para todos: cada `receiveBroadcastStream` novo substituiria
  /// o ouvinte anterior no lado nativo.
  late final Stream<bool> _connectionChanges = connectionChannel.receiveBroadcastStream().cast<bool>();

  @override
  Stream<bool> get connectionChanges => _connectionChanges;

  @override
  Future<bool> startAutoConnect(BluetoothDevice device) async {
    return await methodChannel.invokeMethod<bool>('startAutoConnect', {'address': device.address}) ?? false;
  }

  @override
  Future<List<BluetoothDevice>> getPairedDevices() async {
    final rawDevices = await methodChannel.invokeMethod('getPairedDevices');

    return BluetoothDevice.parseDevices(rawDevices.cast<String>());
  }

  @override
  Future<bool> connectToDevice(BluetoothDevice device) async {
    return await methodChannel.invokeMethod('connectToDevice', {'address': device.address});
  }

  @override
  Future<bool> disconnectFromDevice() async {
    return await methodChannel.invokeMethod('disconnectFromDevice');
  }

  @override
  Future<bool> printData({required String data, required FS fontSize, required TA textAlign, required bool bold}) async {
    return await methodChannel.invokeMethod('printData', {
      'data': data,
      'fontSize': fontSize.index,
      'textAlign': textAlign.index,
      'bold': bold,
    });
  }

  @override
  Future<void> printEmptyLine({required int callTimes}) async {
    await methodChannel.invokeMethod('printEmptyLine', {'callTimes': callTimes});
  }

  @override
  Future<bool> isConnected() async {
    return await methodChannel.invokeMethod('isConnected');
  }

  @override
  Future<bool> printImage({required Uint8List bytes, required TA textAlign}) async {
    return await methodChannel.invokeMethod('printImage', {'data': bytes, 'textAlign': textAlign.index});
  }

  @override
  Future<void> requestBluetoothPermissions() async {
    await methodChannel.invokeMethod('requestBluetoothPermissions');
  }

  @override
  Future<void> configurePrinter(PaperConfig config) async {
    await methodChannel.invokeMethod('configurePrinter', {
      'paperWidth': config.widthPixels,
      // Ausente quando o chamador não pediu densidade: o lado nativo então
      // não manda `ESC 7` e a impressora fica como veio de fábrica.
      if (config.density != null) 'heatingTime': config.density!.heatingTime,
      // Sempre presente: o nativo não sabe nada de densidade, recebe o ritmo
      // já descontado.
      'linesPerSecond': config.effectiveLinesPerSecond,
    });
  }

  @override
  Future<void> commitPrint() async {
    // O iOS responde `false`, sem lançar, quando a impressora cai no meio do
    // envio. Ignorar isso anunciava o cupom como impresso e, com a reconexão
    // automática, deixava as linhas seguintes saírem soltas no papel.
    final sent = await methodChannel.invokeMethod<bool>('commitPrint');
    if (sent == false) {
      throw PlatformException(code: 'PRINT_ERROR', message: 'The printer disconnected before the data was sent');
    }
  }
}
