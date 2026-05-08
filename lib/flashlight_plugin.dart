import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

class FlashlightPlugin {
  static const MethodChannel _channel = MethodChannel('flashlight_plugin');

  static bool get isSupportedPlatform {
    return defaultTargetPlatform == TargetPlatform.android;
  }

  static Future<void> onLight() async {
    await _setTorch(enabled: true);
  }

  static Future<void> offLight() async {
    await _setTorch(enabled: false);
  }

  static Future<bool> toggleLight() async {
    _ensureSupportedPlatform();
    final isEnabled = await _channel.invokeMethod<bool>('toggleLight');
    return isEnabled ?? false;
  }

  static Future<bool> isLightOn() async {
    _ensureSupportedPlatform();
    final isEnabled = await _channel.invokeMethod<bool>('isLightOn');
    return isEnabled ?? false;
  }

  static Future<void> _setTorch({required bool enabled}) async {
    _ensureSupportedPlatform();
    await _channel.invokeMethod<void>('setLight', <String, bool>{
      'enabled': enabled,
    });
  }

  static void _ensureSupportedPlatform() {
    if (!isSupportedPlatform) {
      throw PlatformException(
        code: 'unsupported_platform',
        message: 'Flashlight control is supported only on Android.',
      );
    }
  }
}
