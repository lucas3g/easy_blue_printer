package com.maktubcompany.easy_blue_printer

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.NonNull
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import com.maktubcompany.easy_blue_printer.plugin.di.AppModule
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import java.util.concurrent.Executors

/** EasyBluePrinterPlugin */
class EasyBluePrinterPlugin: FlutterPlugin, MethodCallHandler, EventChannel.StreamHandler, ActivityAware {
  private lateinit var channel : MethodChannel
  private lateinit var connectionChannel : EventChannel
  private var connectionSink: EventChannel.EventSink? = null

  // `onReceive` roda na thread principal, que é a que o EventSink exige.
  private val linkLostReceiver = LinkLostReceiver { connectionSink?.success(false) }
  private var activity: Activity? = null
  private val printExecutor = Executors.newSingleThreadExecutor()

  override fun onAttachedToEngine(@NonNull flutterPluginBinding: FlutterPlugin.FlutterPluginBinding) {
    channel = MethodChannel(flutterPluginBinding.binaryMessenger, "easy_blue_printer")
    channel.setMethodCallHandler(this)
    connectionChannel = EventChannel(flutterPluginBinding.binaryMessenger, "easy_blue_printer/connection")
    connectionChannel.setStreamHandler(this)
    linkLostReceiver.register(flutterPluginBinding.applicationContext)
  }

  override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
    connectionSink = events
  }

  override fun onCancel(arguments: Any?) {
    connectionSink = null
  }

  override fun onMethodCall(call: MethodCall, result: Result) {
    when (call.method) {
      "requestBluetoothPermissions" -> {
        if (activity != null) {
          requestBluetoothPermissions(result)
        } else {
          result.error("ACTIVITY_NULL", "Activity is null. Cannot request permissions.", null)
        }
      }

      "getPairedDevices" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        Thread {
          try {
            val devices = AppModule.getPairedDevices.execute().map { "${it.name} (${it.address})" }
            result.success(devices)
          } catch (e: Exception) {
            result.error("SCAN_ERROR", e.message, null)
          }
        }.start()
      }

      "connectToDevice" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        val address = call.argument<String>("address")
        if (address == null) {
          result.error("400", "Address is required", null)
          return
        }

        Thread {
          try {
            val connected = AppModule.connectDeviceUseCase.execute(address)
            result.success(connected)
          } catch (e: Exception) {
            result.error("CONNECTION_ERROR", e.message, null)
          }
        }.start()
      }

      // O Bluetooth clássico não tem espera do sistema: `false` diz ao app que
      // as novas tentativas são por conta dele.
      "startAutoConnect" -> result.success(false)

      "printData" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        val data = call.argument<String>("data")
        val fontSize = call.argument<Int>("fontSize")
        val align = call.argument<Int>("textAlign")
        val bold = call.argument<Boolean>("bold")

        if (data == null || fontSize == null || align == null || bold == null) {
          result.error("400", "Invalid arguments", null)
          return
        }

        printExecutor.submit {
          try {
            val printed = AppModule.printUseCase.execute(data, fontSize, align, bold)
            result.success(printed)
          } catch (e: Exception) {
            result.error("PRINT_ERROR", e.message, null)
          }
        }
      }

      "printEmptyLine" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        val callTimes = call.argument<Int>("callTimes")
        if (callTimes == null) {
          result.error("400", "Invalid arguments", null)
          return
        }

        printExecutor.submit {
          try {
            val printed = AppModule.feedLineUseCase.execute(callTimes)
            result.success(printed)
          } catch (e: Exception) {
            result.error("PRINT_ERROR", e.message, null)
          }
        }
      }

      "disconnectFromDevice" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        Thread {
          try {
            val disconnected = AppModule.disconnectDeviceUseCase.execute()
            result.success(disconnected)
          } catch (e: Exception) {
            result.error("DISCONNECT_ERROR", e.message, null)
          }
        }.start()
      }

      "isConnected" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        Thread {
          try {
            val connected = AppModule.isConnectedUseCase.execute()
            result.success(connected)
          } catch (e: Exception) {
            result.error("CONNECTION_CHECK_ERROR", e.message, null)
          }
        }.start()
      }
      "printImage" -> {
        if (!hasBluetoothPermissions()) {
          result.error("PERMISSION_DENIED", "Bluetooth permissions are required", null)
          return
        }

        val data = call.argument<ByteArray>("data")
        val align = call.argument<Int>("textAlign")

        if (data == null || align == null) {
          result.error("400", "Invalid arguments", null)
          return
        }

        printExecutor.submit {
          try {
            val printed = AppModule.printImageUseCase.execute(data, align)
            result.success(printed)
          } catch (e: Exception) {
            result.error("PRINT_ERROR", e.message, null)
          }
        }
        }

      "configurePrinter" -> {
        val paperWidth = call.argument<Int>("paperWidth")
        if (paperWidth == null) {
          result.error("400", "paperWidth is required", null)
          return
        }
        AppModule.configurePrinterUseCase.execute(
          paperWidth,
          call.argument<Int>("heatingTime"),
          call.argument<Int>("linesPerSecond"),
        )
        result.success(null)
      }

      "commitPrint" -> {
        printExecutor.submit {
          try {
            val committed = AppModule.commitPrintUseCase.execute()
            result.success(committed)
          } catch (e: Exception) {
            result.error("PRINT_ERROR", e.message, null)
          }
        }
      }

      else -> result.notImplemented()
    }
  }

  override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
    channel.setMethodCallHandler(null)
    connectionChannel.setStreamHandler(null)
    connectionSink = null
    binding.applicationContext.unregisterReceiver(linkLostReceiver)
  }


  private fun hasBluetoothPermissions(): Boolean {
    if (activity == null) return false

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // Android 12+
      ContextCompat.checkSelfPermission(activity!!, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
              ContextCompat.checkSelfPermission(activity!!, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
    } else {
      true // Android 11 ou inferior
    }
  }

  private fun requestBluetoothPermissions(result: Result) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ActivityCompat.requestPermissions(
        activity!!,
        arrayOf(
          Manifest.permission.BLUETOOTH_CONNECT,
          Manifest.permission.BLUETOOTH_SCAN
        ),
        BLUETOOTH_PERMISSION_REQUEST_CODE
      )
      result.success("Solicitação de permissões enviada")
    } else {
      result.success("Permissões não são necessárias para esta versão do Android")
    }
  }

  override fun onAttachedToActivity(binding: ActivityPluginBinding) {
    activity = binding.activity
  }

  override fun onDetachedFromActivity() {
    activity = null
  }

  override fun onDetachedFromActivityForConfigChanges() {
    activity = null
  }

  override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
    activity = binding.activity
  }


  companion object {
    private const val BLUETOOTH_PERMISSION_REQUEST_CODE = 101
  }

}
