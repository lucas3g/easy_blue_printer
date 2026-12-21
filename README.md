# Easy Blue Printer

[![pub package](https://img.shields.io/pub/v/easy_blue_printer.svg)](https://pub.dev/packages/easy_blue_printer)
[![license](https://img.shields.io/badge/license-MIT-blue.svg)](https://opensource.org/licenses/MIT)
[![platform](https://img.shields.io/badge/platform-Android%20%7C%20iOS-lightgrey.svg)]()

A Flutter plugin for Bluetooth thermal printers. Scan, connect, and print text or images with just a few lines of code.

**[English](#english)** | **[Portugues](#portugues)**

---

# English

## Features

- Scan nearby Bluetooth devices
- Connect and disconnect from printers
- Print text with font size, alignment, and bold options
- Print images from bytes
- Print empty lines (paper feed)
- Check connection status
- Reconnect automatically when the printer is turned on (iOS) and be told when it drops
- Configure paper roll size (58mm, 80mm, or custom) for accurate image printing
- **Built-in print queue** — sequential, non-concurrent writes with no manual delays needed
- Works on **Android** and **iOS**

## Supported Platforms

| Platform | Minimum Version |
|----------|----------------|
| Android  | SDK 24 (7.0)   |
| iOS      | 13.0           |
| Flutter  | 3.44.0         |
| Dart     | 3.12.0         |

On iOS the plugin ships both a **Swift Package** (`ios/easy_blue_printer/Package.swift`) and a
**CocoaPods** podspec, so it works with either integration — no extra setup required.

On Android the plugin uses **Built-in Kotlin**: it no longer applies the Kotlin Gradle Plugin,
so it does not trigger the `plugins that apply Kotlin Gradle Plugin (KGP)` build warning.

## Installation

Add to your `pubspec.yaml`:

```yaml
dependencies:
  easy_blue_printer: ^latest_version
```

Then run:

```bash
flutter pub get
```

## Platform Setup

### Android

Add these permissions to `android/app/src/main/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.BLUETOOTH" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" />

    <application ...>
```

> On Android 12+ the plugin automatically requests runtime permissions.

### iOS

Add these keys to `ios/Runner/Info.plist`:

```xml
<key>NSBluetoothAlwaysUsageDescription</key>
<string>This app needs Bluetooth to connect to printers</string>

<key>NSBluetoothPeripheralUsageDescription</key>
<string>This app needs Bluetooth to connect to printers</string>
```

#### Which printers an iPhone can see

iOS only lets apps talk to **Bluetooth Low Energy (BLE)** devices. A printer that only speaks
Bluetooth Classic (SPP) never shows up on an iPhone — in this or any other app — no matter the
brand. Look for "BLE", "Bluetooth 4.0" or "dual mode" on the spec sheet. (Classic printers
certified under Apple's MFi program use the ExternalAccessory framework, which requires the
manufacturer to register your app with Apple and is not supported by this plugin.)

The scan lists BLE printers that are advertising and also those already connected to the
iPhone — paired in Settings or held by another app — which stop advertising while connected.
A printer connected to **another phone** stops advertising too, and only appears once released.

## Quick Start

```dart
import 'package:easy_blue_printer/easy_blue_printer.dart';

final printer = EasyBluePrinter.instance;

// 1. Scan for devices
final devices = await printer.getPairedDevices();

// 2. Connect to a device
final connected = await printer.connectToDevice(devices.first);

// 3. Configure paper roll size (call once after connecting)
await printer.configurePrinter(PaperConfig.roll80mm); // or PaperConfig.roll58mm

// 4. Print text
await printer.printData(
  data: 'Hello, World!',
  fontSize: FS.medium,
  textAlign: TA.center,
  bold: true,
);

// 5. Feed paper
await printer.printEmptyLine(callTimes: 5);

// 6. Disconnect
await printer.disconnectFromDevice();
```

## API Reference

### `EasyBluePrinter.instance`

Singleton instance. Use this to access all methods.

---

### `getPairedDevices()`

Scans and returns a list of available Bluetooth devices.

```dart
Future<List<BluetoothDevice>> getPairedDevices()
```

**Returns:** List of `BluetoothDevice` objects with `name` and `address` properties.

On Android it returns the bonded devices. On iOS it scans for 5 seconds and returns printers
first, nearest first; the `address` is the identifier iOS assigns to the device on that iPhone.
Throws a `PlatformException` with code `PERMISSION_DENIED` when Bluetooth permission was denied.

---

### `connectToDevice(device)`

Connects to a Bluetooth printer.

```dart
Future<bool> connectToDevice(BluetoothDevice device)
```

| Parameter | Type | Description |
|-----------|------|-------------|
| `device` | `BluetoothDevice` | Device returned by `getPairedDevices()` |

**Returns:** `true` if connected successfully.

---

### `disconnectFromDevice()`

Disconnects from the current printer.

```dart
Future<bool> disconnectFromDevice()
```

**Returns:** `true` if disconnected successfully.

---

### `startAutoConnect(device)`

Waits for a known printer and connects as soon as it is turned on or back in range.

```dart
Future<bool> startAutoConnect(BluetoothDevice device)
```

**Returns:** `true` when the system took over the wait (iOS) — follow `connectionChanges` to know when it connects. `false` when it cannot: always on Android, where Bluetooth Classic has no such feature. In that case call `connectToDevice` again from time to time; each attempt with the printer off keeps the radio busy for about 5 seconds, so space them out.

The wait ends with `disconnectFromDevice()`.

---

### `connectionChanges`

Connection changes that did not come from a call: `false` when the printer drops, `true` when the automatic connection completes.

```dart
Stream<bool> get connectionChanges
```

On Android the system may take around 20 seconds to notice that a printer was turned off.

---

### `printData(...)`

Prints formatted text.

```dart
Future<bool> printData({
  required String data,
  required FS fontSize,
  required TA textAlign,
  required bool bold,
})
```

| Parameter   | Type   | Description              |
|-------------|--------|--------------------------|
| `data`      | `String` | Text to print           |
| `fontSize`  | `FS`     | Font size (see Enums)   |
| `textAlign` | `TA`     | Alignment (see Enums)   |
| `bold`      | `bool`   | Enable bold text        |

**Returns:** `true` if printed successfully.

---

### `printEmptyLine(callTimes)`

Feeds paper by printing empty lines.

```dart
Future<void> printEmptyLine({required int callTimes})
```

| Parameter   | Type  | Description                  |
|-------------|-------|------------------------------|
| `callTimes` | `int` | Number of empty lines to print |

---

### `printImage(bytes, textAlign)`

Prints an image on the thermal printer.

```dart
Future<bool> printImage({
  required Uint8List bytes,
  required TA textAlign,
})
```

| Parameter   | Type        | Description                   |
|-------------|-------------|-------------------------------|
| `bytes`     | `Uint8List` | Image data as bytes           |
| `textAlign` | `TA`        | Image alignment (see Enums)   |

**Returns:** `true` if printed successfully.

**Example — print from assets:**

```dart
import 'package:flutter/services.dart';

final byteData = await rootBundle.load('assets/images/logo.png');
final bytes = byteData.buffer.asUint8List();

await printer.printImage(bytes: bytes, textAlign: TA.center);
```

---

### `configurePrinter(config)`

Configures the paper roll size used when printing images. Call this once after connecting to the printer.

```dart
Future<void> configurePrinter(PaperConfig config)
```

| Parameter | Type          | Description               |
|-----------|---------------|---------------------------|
| `config`  | `PaperConfig` | Paper roll configuration  |

**Example:**

```dart
// 58mm roll (default)
await printer.configurePrinter(PaperConfig.roll58mm);

// 80mm roll
await printer.configurePrinter(PaperConfig.roll80mm);

// Custom width in pixels
await printer.configurePrinter(PaperConfig(widthPixels: 480));
```

> Only affects `printImage`. Text printing is handled by the printer firmware and does not require this configuration.

---

### `isConnected()`

Checks if a printer is currently connected.

```dart
Future<bool> isConnected()
```

**Returns:** `true` if connected.

---

### `commandDelay`

Configurable delay applied between consecutive print commands. The built-in queue already serializes all commands; this delay gives the printer extra time to process each command before the next one arrives.

```dart
Duration commandDelay  // default: Duration(milliseconds: 100)
```

**Example:**

```dart
// Increase for slower printers that still show corrupted output
printer.commandDelay = const Duration(milliseconds: 150);

// Disable for fast printers that don't need it
printer.commandDelay = Duration.zero;
```

> Only applies between queued print commands. Does not add latency after the last command in a batch.

---

## Enums

### `FS` — Font Size

| Value    | Description     |
|----------|-----------------|
| `FS.normal` | Normal size  |
| `FS.medium` | Medium size  |
| `FS.large`  | Large size   |
| `FS.huge`   | Extra large  |

### `TA` — Text Alignment

| Value      | Description   |
|------------|---------------|
| `TA.left`   | Left align   |
| `TA.center` | Center align |
| `TA.right`  | Right align  |

### `PaperConfig` — Paper Roll Size

| Value / Constructor              | Width    | Description                        |
|----------------------------------|----------|------------------------------------|
| `PaperConfig.roll58mm`           | 384 px   | 58mm roll (most common, default)   |
| `PaperConfig.roll80mm`           | 576 px   | 80mm roll                          |
| `PaperConfig(widthPixels: n)`    | custom   | Any custom width in pixels         |

### `PrintDensity` — Print Darkness

Optional. Controls how much the thermal head heats each dot (`ESC 7`). More heat darkens the
stroke and makes small text and barcodes easier to read, at the cost of printing slightly slower
and wearing the head faster.

| Value                    | Heating time | Description                                         |
|--------------------------|--------------|-----------------------------------------------------|
| _omitted_ (default)      | —            | Sends no command; keeps the printer's factory value |
| `PrintDensity.normal`    | 80           | Factory default of most thermal printers            |
| `PrintDensity.dark`      | 120          | One step darker — usually fixes faded small text    |
| `PrintDensity.darkest`   | 160          | Practical limit before the stroke starts to blur    |

```dart
// Darker print on an 80mm roll
await printer.configurePrinter(
  PaperConfig.roll80mm.copyWith(density: PrintDensity.dark),
);
```

> Not every printer implements `ESC 7`. Most that don't simply ignore it, but a few print the
> parameters as text — that is why nothing is sent unless you ask for a density.

### Send rate — `linesPerSecond`

Bluetooth thermal printers have no flow control the plugin can rely on, so data is paced to
the speed the paper comes out: `linesPerSecond` raster lines per second (default
`PaperConfig.defaultLinesPerSecond`, 250 ≈ 31 mm/s at 203 dpi). A darker `density` slows the
print head, so the rate is reduced automatically (`dark` ×0.75, `darkest` ×0.6).

If the end of a long image comes out as random characters, the printer's buffer overflowed:
lower the rate. Going too low only makes printing slower.

```dart
await printer.configurePrinter(
  const PaperConfig(widthPixels: 576, density: PrintDensity.dark, linesPerSecond: 200),
);
```

## Complete Example

```dart
import 'package:easy_blue_printer/easy_blue_printer.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() => runApp(const MyApp());

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(home: const PrinterPage());
  }
}

class PrinterPage extends StatefulWidget {
  const PrinterPage({super.key});

  @override
  State<PrinterPage> createState() => _PrinterPageState();
}

class _PrinterPageState extends State<PrinterPage> {
  final printer = EasyBluePrinter.instance;

  List<BluetoothDevice> devices = [];
  bool isConnected = false;
  bool isLoading = false;

  Future<void> scan() async {
    setState(() => isLoading = true);
    devices = await printer.getPairedDevices();
    setState(() => isLoading = false);
  }

  Future<void> connect(BluetoothDevice device) async {
    setState(() => isLoading = true);
    isConnected = await printer.connectToDevice(device);
    setState(() => isLoading = false);
  }

  Future<void> printReceipt() async {
    await printer.printData(
      data: 'My Store',
      fontSize: FS.large,
      textAlign: TA.center,
      bold: true,
    );
    await printer.printData(
      data: '------------------------',
      fontSize: FS.normal,
      textAlign: TA.center,
      bold: false,
    );
    await printer.printData(
      data: 'Item 1          R$ 10.00',
      fontSize: FS.normal,
      textAlign: TA.left,
      bold: false,
    );
    await printer.printData(
      data: 'Item 2          R$ 25.00',
      fontSize: FS.normal,
      textAlign: TA.left,
      bold: false,
    );
    await printer.printData(
      data: '------------------------',
      fontSize: FS.normal,
      textAlign: TA.center,
      bold: false,
    );
    await printer.printData(
      data: 'TOTAL           R$ 35.00',
      fontSize: FS.medium,
      textAlign: TA.left,
      bold: true,
    );
    await printer.printEmptyLine(callTimes: 5);
  }

  Future<void> disconnect() async {
    await printer.disconnectFromDevice();
    setState(() => isConnected = false);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Printer Example')),
      body: Column(
        children: [
          // Scan button
          Padding(
            padding: const EdgeInsets.all(16),
            child: ElevatedButton(
              onPressed: isLoading ? null : scan,
              child: isLoading
                  ? const CircularProgressIndicator()
                  : const Text('Scan Devices'),
            ),
          ),

          // Device list
          Expanded(
            child: ListView.builder(
              itemCount: devices.length,
              itemBuilder: (context, index) {
                final device = devices[index];
                return ListTile(
                  title: Text(device.name),
                  subtitle: Text(device.address),
                  onTap: () => connect(device),
                );
              },
            ),
          ),

          // Print and disconnect buttons
          if (isConnected) ...[
            ElevatedButton(
              onPressed: printReceipt,
              child: const Text('Print Receipt'),
            ),
            TextButton(
              onPressed: disconnect,
              child: const Text('Disconnect'),
            ),
            const SizedBox(height: 16),
          ],
        ],
      ),
    );
  }
}
```

## Donations

If this package helped you, consider buying me a coffee!

**PIX:** `17ec92dc-89cf-4eb9-be90-8cab0fc2460c`

## Contributing

Contributions are welcome! Feel free to open a PR or report issues on the [repository](https://github.com/lucas3g/easy_blue_printer).

## License

This project is distributed under the MIT license. See the [LICENSE](LICENSE) file for details.

---

# Portugues

## Funcionalidades

- Escanear dispositivos Bluetooth
- Conectar e desconectar de impressoras
- Imprimir texto com tamanho de fonte, alinhamento e negrito
- Imprimir imagens a partir de bytes
- Imprimir linhas em branco (alimentar papel)
- Verificar status da conexao
- Reconectar sozinho quando a impressora e ligada (iOS) e saber quando ela cai
- Configurar o tamanho da bobina (58mm, 80mm ou customizado) para impressao correta de imagens
- **Fila de impressao embutida** — envios sequenciais e nao concorrentes, sem necessidade de delays manuais
- Funciona no **Android** e **iOS**

## Plataformas Suportadas

| Plataforma | Versao Minima  |
|------------|----------------|
| Android    | SDK 24 (7.0)   |
| iOS        | 13.0           |
| Flutter    | 3.44.0         |
| Dart       | 3.12.0         |

No iOS o plugin fornece tanto um **Swift Package** (`ios/easy_blue_printer/Package.swift`) quanto o
podspec do **CocoaPods**, entao funciona nas duas integracoes sem configuracao extra.

No Android o plugin usa **Built-in Kotlin**: nao aplica mais o Kotlin Gradle Plugin, portanto nao
dispara mais o aviso de build `plugins that apply Kotlin Gradle Plugin (KGP)`.

## Instalacao

Adicione no seu `pubspec.yaml`:

```yaml
dependencies:
  easy_blue_printer: ^latest_version
```

Depois execute:

```bash
flutter pub get
```

## Configuracao por Plataforma

### Android

Adicione estas permissoes no `android/app/src/main/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.BLUETOOTH" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" />

    <application ...>
```

> No Android 12+ o plugin solicita as permissoes automaticamente em tempo de execucao.

### iOS

Adicione estas chaves no `ios/Runner/Info.plist`:

```xml
<key>NSBluetoothAlwaysUsageDescription</key>
<string>Este app precisa do Bluetooth para conectar a impressoras</string>

<key>NSBluetoothPeripheralUsageDescription</key>
<string>Este app precisa do Bluetooth para conectar a impressoras</string>
```

#### Quais impressoras o iPhone enxerga

O iOS só deixa apps falarem com aparelhos **Bluetooth Low Energy (BLE)**. Uma impressora que só
tem Bluetooth Clássico (SPP) nunca aparece no iPhone — nem neste plugin nem em app nenhum —,
seja qual for a marca. Procure "BLE", "Bluetooth 4.0" ou "dual mode" na ficha técnica. (As
clássicas certificadas no programa MFi da Apple usam o framework ExternalAccessory, que exige
que o fabricante cadastre o seu app na Apple, e não são suportadas por este plugin.)

A busca lista as impressoras BLE que estão anunciando e também as que já estão conectadas ao
iPhone — pareadas nos Ajustes ou presas a outro app —, que param de anunciar enquanto conectadas.
Uma impressora conectada a **outro celular** também para de anunciar, e só aparece depois de solta.

## Inicio Rapido

```dart
import 'package:easy_blue_printer/easy_blue_printer.dart';

final printer = EasyBluePrinter.instance;

// 1. Escanear dispositivos
final devices = await printer.getPairedDevices();

// 2. Conectar a um dispositivo
final connected = await printer.connectToDevice(devices.first);

// 3. Configurar tamanho da bobina (chamar uma vez apos conectar)
await printer.configurePrinter(PaperConfig.roll80mm); // ou PaperConfig.roll58mm

// 4. Imprimir texto
await printer.printData(
  data: 'Ola, Mundo!',
  fontSize: FS.medium,
  textAlign: TA.center,
  bold: true,
);

// 5. Alimentar papel
await printer.printEmptyLine(callTimes: 5);

// 6. Desconectar
await printer.disconnectFromDevice();
```

## Referencia da API

### `EasyBluePrinter.instance`

Instancia singleton. Use para acessar todos os metodos.

---

### `getPairedDevices()`

Escaneia e retorna uma lista de dispositivos Bluetooth disponiveis.

```dart
Future<List<BluetoothDevice>> getPairedDevices()
```

**Retorno:** Lista de objetos `BluetoothDevice` com as propriedades `name` e `address`.

No Android devolve os aparelhos pareados. No iOS busca por 5 segundos e devolve as impressoras
primeiro, das mais próximas para as mais distantes; o `address` é o identificador que o iOS dá
ao aparelho naquele iPhone. Lança `PlatformException` com código `PERMISSION_DENIED` quando a
permissão de Bluetooth foi negada.

---

### `connectToDevice(device)`

Conecta a uma impressora Bluetooth.

```dart
Future<bool> connectToDevice(BluetoothDevice device)
```

| Parametro | Tipo | Descricao |
|-----------|------|-----------|
| `device` | `BluetoothDevice` | Dispositivo retornado por `getPairedDevices()` |

**Retorno:** `true` se conectou com sucesso.

---

### `disconnectFromDevice()`

Desconecta da impressora atual.

```dart
Future<bool> disconnectFromDevice()
```

**Retorno:** `true` se desconectou com sucesso.

---

### `startAutoConnect(device)`

Espera por uma impressora conhecida e conecta assim que ela for ligada ou voltar ao alcance.

```dart
Future<bool> startAutoConnect(BluetoothDevice device)
```

**Retorno:** `true` quando o sistema assumiu a espera (iOS) — acompanhe `connectionChanges` para saber quando conectou. `false` quando nao da: sempre no Android, onde o Bluetooth classico nao tem esse recurso. Nesse caso chame `connectToDevice` de novo de tempos em tempos; cada tentativa com a impressora desligada ocupa o radio por cerca de 5 segundos, entao deixe um intervalo entre elas.

A espera termina com `disconnectFromDevice()`.

---

### `connectionChanges`

Mudancas de conexao que nao vieram de uma chamada: `false` quando a impressora cai, `true` quando a conexao automatica se completa.

```dart
Stream<bool> get connectionChanges
```

No Android o sistema pode levar cerca de 20 segundos para perceber que a impressora foi desligada.

---

### `printData(...)`

Imprime texto formatado.

```dart
Future<bool> printData({
  required String data,
  required FS fontSize,
  required TA textAlign,
  required bool bold,
})
```

| Parametro   | Tipo     | Descricao                    |
|-------------|----------|------------------------------|
| `data`      | `String` | Texto para imprimir          |
| `fontSize`  | `FS`     | Tamanho da fonte (ver Enums) |
| `textAlign` | `TA`     | Alinhamento (ver Enums)      |
| `bold`      | `bool`   | Ativar negrito               |

**Retorno:** `true` se imprimiu com sucesso.

---

### `printEmptyLine(callTimes)`

Alimenta o papel imprimindo linhas em branco.

```dart
Future<void> printEmptyLine({required int callTimes})
```

| Parametro   | Tipo  | Descricao                        |
|-------------|-------|----------------------------------|
| `callTimes` | `int` | Quantidade de linhas em branco   |

---

### `printImage(bytes, textAlign)`

Imprime uma imagem na impressora termica.

```dart
Future<bool> printImage({
  required Uint8List bytes,
  required TA textAlign,
})
```

| Parametro   | Tipo        | Descricao                         |
|-------------|-------------|-----------------------------------|
| `bytes`     | `Uint8List` | Dados da imagem em bytes          |
| `textAlign` | `TA`        | Alinhamento da imagem (ver Enums) |

**Retorno:** `true` se imprimiu com sucesso.

**Exemplo — imprimir dos assets:**

```dart
import 'package:flutter/services.dart';

final byteData = await rootBundle.load('assets/images/logo.png');
final bytes = byteData.buffer.asUint8List();

await printer.printImage(bytes: bytes, textAlign: TA.center);
```

---

### `configurePrinter(config)`

Configura o tamanho da bobina utilizado na impressao de imagens. Chame uma vez apos conectar na impressora.

```dart
Future<void> configurePrinter(PaperConfig config)
```

| Parametro | Tipo          | Descricao                    |
|-----------|---------------|------------------------------|
| `config`  | `PaperConfig` | Configuracao da bobina       |

**Exemplo:**

```dart
// Bobina 58mm (padrao)
await printer.configurePrinter(PaperConfig.roll58mm);

// Bobina 80mm
await printer.configurePrinter(PaperConfig.roll80mm);

// Largura customizada em pixels
await printer.configurePrinter(PaperConfig(widthPixels: 480));
```

> Afeta apenas `printImage`. A impressao de texto e controlada pelo firmware da impressora e nao precisa desta configuracao.

---

### `isConnected()`

Verifica se uma impressora esta conectada.

```dart
Future<bool> isConnected()
```

**Retorno:** `true` se estiver conectado.

---

### `commandDelay`

Delay configuravel aplicado entre comandos de impressao consecutivos. A fila interna ja serializa todos os comandos; este delay da tempo extra para a impressora processar cada comando antes do proximo chegar.

```dart
Duration commandDelay  // padrao: Duration(milliseconds: 100)
```

**Exemplo:**

```dart
// Aumentar para impressoras mais lentas que ainda mostram caracteres invalidos
printer.commandDelay = const Duration(milliseconds: 150);

// Desativar para impressoras rapidas que nao precisam
printer.commandDelay = Duration.zero;
```

> Aplicado apenas entre comandos enfileirados. Nao adiciona latencia apos o ultimo comando de um lote.

---

## Enums

### `FS` — Tamanho da Fonte

| Valor       | Descricao       |
|-------------|-----------------|
| `FS.normal` | Tamanho normal  |
| `FS.medium` | Tamanho medio   |
| `FS.large`  | Tamanho grande  |
| `FS.huge`   | Tamanho extra grande |

### `TA` — Alinhamento do Texto

| Valor       | Descricao            |
|-------------|----------------------|
| `TA.left`   | Alinhar a esquerda   |
| `TA.center` | Centralizar          |
| `TA.right`  | Alinhar a direita    |

### `PaperConfig` — Tamanho da Bobina

| Valor / Construtor               | Largura  | Descricao                               |
|----------------------------------|----------|-----------------------------------------|
| `PaperConfig.roll58mm`           | 384 px   | Bobina de 58mm (mais comum, padrao)     |
| `PaperConfig.roll80mm`           | 576 px   | Bobina de 80mm                          |
| `PaperConfig(widthPixels: n)`    | custom   | Qualquer largura customizada em pixels  |

### `PrintDensity` — Densidade de Impressao

Opcional. Controla quanto a cabeca termica aquece a cada ponto (`ESC 7`). Mais calor escurece o
traco e melhora a leitura de texto pequeno e de codigos de barras, ao custo de imprimir um pouco
mais devagar e de gastar mais a cabeca.

| Valor                    | Aquecimento | Descricao                                                |
|--------------------------|-------------|----------------------------------------------------------|
| _omitido_ (padrao)       | —           | Nao envia comando; mantem o valor de fabrica da impressora |
| `PrintDensity.normal`    | 80          | Padrao de fabrica da maioria das termicas                 |
| `PrintDensity.dark`      | 120         | Um passo mais escuro — resolve texto miudo apagado        |
| `PrintDensity.darkest`   | 160         | Limite pratico antes de o traco comecar a borrar          |

```dart
// Impressao mais escura numa bobina de 80mm
await printer.configurePrinter(
  PaperConfig.roll80mm.copyWith(density: PrintDensity.dark),
);
```

> Nem toda impressora implementa o `ESC 7`. A maioria das que nao implementam simplesmente o
> ignora, mas ha modelos que imprimem os parametros como texto — por isso nada e enviado a menos
> que voce peca uma densidade.

### Ritmo de envio — `linesPerSecond`

As termicas Bluetooth nao tem um controle de fluxo em que o plugin possa confiar, entao o envio
acompanha a velocidade do papel: `linesPerSecond` linhas de raster por segundo (padrao
`PaperConfig.defaultLinesPerSecond`, 250 ≈ 31 mm/s a 203 dpi). Uma `density` mais escura deixa
a cabeca mais lenta, e o ritmo cai sozinho (`dark` ×0,75, `darkest` ×0,6).

Se o fim de uma imagem longa sair como caracteres soltos, o buffer da impressora estourou:
baixe o ritmo. Baixo demais so deixa a impressao mais lenta.

```dart
await printer.configurePrinter(
  const PaperConfig(widthPixels: 576, density: PrintDensity.dark, linesPerSecond: 200),
);
```

## Exemplo Completo

```dart
import 'package:easy_blue_printer/easy_blue_printer.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() => runApp(const MyApp());

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(home: const PrinterPage());
  }
}

class PrinterPage extends StatefulWidget {
  const PrinterPage({super.key});

  @override
  State<PrinterPage> createState() => _PrinterPageState();
}

class _PrinterPageState extends State<PrinterPage> {
  final printer = EasyBluePrinter.instance;

  List<BluetoothDevice> devices = [];
  bool isConnected = false;
  bool isLoading = false;

  Future<void> scan() async {
    setState(() => isLoading = true);
    devices = await printer.getPairedDevices();
    setState(() => isLoading = false);
  }

  Future<void> connect(BluetoothDevice device) async {
    setState(() => isLoading = true);
    isConnected = await printer.connectToDevice(device);
    setState(() => isLoading = false);
  }

  Future<void> printReceipt() async {
    await printer.printData(
      data: 'Minha Loja',
      fontSize: FS.large,
      textAlign: TA.center,
      bold: true,
    );
    await printer.printData(
      data: '------------------------',
      fontSize: FS.normal,
      textAlign: TA.center,
      bold: false,
    );
    await printer.printData(
      data: 'Item 1          R\$ 10,00',
      fontSize: FS.normal,
      textAlign: TA.left,
      bold: false,
    );
    await printer.printData(
      data: 'Item 2          R\$ 25,00',
      fontSize: FS.normal,
      textAlign: TA.left,
      bold: false,
    );
    await printer.printData(
      data: '------------------------',
      fontSize: FS.normal,
      textAlign: TA.center,
      bold: false,
    );
    await printer.printData(
      data: 'TOTAL           R\$ 35,00',
      fontSize: FS.medium,
      textAlign: TA.left,
      bold: true,
    );
    await printer.printEmptyLine(callTimes: 5);
  }

  Future<void> disconnect() async {
    await printer.disconnectFromDevice();
    setState(() => isConnected = false);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Exemplo Impressora')),
      body: Column(
        children: [
          // Botao de escanear
          Padding(
            padding: const EdgeInsets.all(16),
            child: ElevatedButton(
              onPressed: isLoading ? null : scan,
              child: isLoading
                  ? const CircularProgressIndicator()
                  : const Text('Escanear Dispositivos'),
            ),
          ),

          // Lista de dispositivos
          Expanded(
            child: ListView.builder(
              itemCount: devices.length,
              itemBuilder: (context, index) {
                final device = devices[index];
                return ListTile(
                  title: Text(device.name),
                  subtitle: Text(device.address),
                  onTap: () => connect(device),
                );
              },
            ),
          ),

          // Botoes de imprimir e desconectar
          if (isConnected) ...[
            ElevatedButton(
              onPressed: printReceipt,
              child: const Text('Imprimir Recibo'),
            ),
            TextButton(
              onPressed: disconnect,
              child: const Text('Desconectar'),
            ),
            const SizedBox(height: 16),
          ],
        ],
      ),
    );
  }
}
```

## Doacoes

Se este pacote te ajudou, considere me pagar um cafe!

**PIX:** `17ec92dc-89cf-4eb9-be90-8cab0fc2460c`

## Contribuindo

Contribuicoes sao bem-vindas! Sinta-se a vontade para abrir um PR ou reportar problemas no [repositorio](https://github.com/lucas3g/easy_blue_printer).

## Licenca

Este projeto e distribuido sob a licenca MIT. Veja o arquivo [LICENSE](LICENSE) para mais detalhes.
