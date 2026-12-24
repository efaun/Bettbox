import 'package:flutter/services.dart';

class KeepAliveBridge {
  static const MethodChannel _channel = MethodChannel('bettbox/keep_alive');

  Future<Map<String, Object?>> getStatus() async {
    final status = await _channel.invokeMapMethod<Object?, Object?>(
      'getStatus',
    );
    return status?.map((key, value) => MapEntry(key.toString(), value)) ?? {};
  }

  Future<Map<String, Object?>> setShizukuEnabled(bool enabled) async {
    final result = await _channel.invokeMapMethod<Object?, Object?>(
      'setShizukuEnabled',
      {'enabled': enabled},
    );
    return result?.map((key, value) => MapEntry(key.toString(), value)) ?? {};
  }

  Future<Map<String, Object?>> setWatchdogLogsEnabled(bool enabled) async {
    final result = await _channel.invokeMapMethod<Object?, Object?>(
      'setWatchdogLogsEnabled',
      {'enabled': enabled},
    );
    return result?.map((key, value) => MapEntry(key.toString(), value)) ?? {};
  }

  Future<bool> openShizuku() async =>
      await _channel.invokeMethod<bool>('openShizuku') ?? false;
}
