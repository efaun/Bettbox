import 'package:bett_box/common/common.dart';
import 'package:bett_box/plugins/keep_alive.dart';
import 'package:material_ui/material_ui.dart';
import 'package:bett_box/widgets/widgets.dart';

class KeepAliveSection extends StatefulWidget {
  const KeepAliveSection({super.key});

  @override
  State<KeepAliveSection> createState() => _KeepAliveSectionState();
}

class _KeepAliveSectionState extends State<KeepAliveSection>
    with WidgetsBindingObserver {
  static const _title = 'Shizuku 看门狗';
  static const _shizukuHelp =
      '授权后仅在 Bettbox VPN/代理运行期间监测服务。需先启动 Shizuku；设备重启后可能需要重新启动服务。';
  static const _disabled = '未开启';
  static const _serverUnavailable = 'Shizuku 服务未运行或未安装';
  static const _shizukuUnsupported = 'Shizuku 版本过旧，请升级到 API 12 或更新版本';
  static const _permissionMissing = '尚未授予 Shizuku 权限';
  static const _waitingForCore = '已启用，等待 VPN/代理启动';
  static const _watchdogActiveLabel = '看门狗运行中';
  static const _watchdogStopped = '看门狗未运行';
  static const _loadingStatus = '正在读取状态…';
  static const _openShizukuLabel = '打开 Shizuku';
  static const _shizukuError = '无法启动 Shizuku 看门狗，请检查 Shizuku 状态和授权';
  static const _watchdogLogsTitle = '看门狗日志';
  static const _watchdogLogsHelp = '记录看门狗诊断信息到 logcat 和手机本地文件；不影响软件其他日志。默认关闭。';
  static const _watchdogLogsError = '无法更新看门狗日志设置';

  final KeepAliveBridge _keepAlive = KeepAliveBridge();
  Map<String, Object?> _status = const {};
  bool _loading = true;

  bool get _shizukuEnabled => _status['shizukuEnabled'] == true;
  bool get _shizukuAvailable => _status['shizukuAvailable'] == true;
  bool get _shizukuSupported => _status['shizukuSupported'] == true;
  bool get _shizukuPermissionGranted =>
      _status['shizukuPermissionGranted'] == true;
  bool get _watchdogRunning => _status['watchdogRunning'] == true;
  bool get _coreActive => _status['coreActive'] == true;
  bool get _watchdogLogsEnabled => _status['watchdogLogsEnabled'] == true;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshStatus();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _refreshStatus();
  }

  Future<void> _refreshStatus() async {
    try {
      final status = await _keepAlive.getStatus();
      if (!mounted) return;
      setState(() {
        _status = status;
        _loading = false;
      });
    } catch (error) {
      commonPrint.warn(
        'Read keep-alive status failed: $error',
        module: 'System',
      );
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _setShizukuEnabled(bool enabled) async {
    try {
      final result = await _keepAlive.setShizukuEnabled(enabled);
      await _refreshStatus();
      if (enabled && result['enabled'] != true && mounted) {
        context.showSnackBar(_shizukuError);
      }
    } catch (error) {
      commonPrint.warn(
        'Update Shizuku keep-alive failed: $error',
        module: 'System',
      );
      await _refreshStatus();
      if (mounted) context.showSnackBar(_shizukuError);
    }
  }

  Future<void> _openShizuku() async {
    try {
      final opened = await _keepAlive.openShizuku();
      if (!opened && mounted) context.showSnackBar(_serverUnavailable);
    } catch (error) {
      commonPrint.warn('Open Shizuku failed: $error', module: 'System');
      if (mounted) context.showSnackBar(_serverUnavailable);
    }
  }

  Future<void> _setWatchdogLogsEnabled(bool enabled) async {
    try {
      final result = await _keepAlive.setWatchdogLogsEnabled(enabled);
      await _refreshStatus();
      if (result['enabled'] != true && mounted) {
        context.showSnackBar(_watchdogLogsError);
      }
    } catch (error) {
      commonPrint.warn('Update watchdog logs failed: $error', module: 'System');
      await _refreshStatus();
      if (mounted) context.showSnackBar(_watchdogLogsError);
    }
  }

  String get _shizukuStatus {
    if (!_shizukuEnabled) return _disabled;
    if (!_shizukuAvailable) return _serverUnavailable;
    if (!_shizukuSupported) return _shizukuUnsupported;
    if (!_shizukuPermissionGranted) return _permissionMissing;
    if (!_coreActive) return _waitingForCore;
    return _watchdogRunning ? _watchdogActiveLabel : _watchdogStopped;
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) {
      return Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          ListItem(
            title: const Text(_title),
            subtitle: const Text('$_shizukuHelp\n$_loadingStatus'),
            trailing: const SizedBox(
              width: 48,
              height: 32,
              child: Center(
                child: SizedBox(
                  width: 18,
                  height: 18,
                  child: CircularProgressIndicator(strokeWidth: 2),
                ),
              ),
            ),
          ),
        ],
      );
    }

    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        ListItem.switchItem(
          title: const Text(_title),
          subtitle: Text('$_shizukuHelp\n$_shizukuStatus'),
          delegate: SwitchDelegate(
            value: _shizukuEnabled,
            onChanged: _setShizukuEnabled,
          ),
        ),
        ListItem.switchItem(
          title: const Text(_watchdogLogsTitle),
          subtitle: const Text(_watchdogLogsHelp),
          delegate: SwitchDelegate(
            value: _watchdogLogsEnabled,
            onChanged: _setWatchdogLogsEnabled,
          ),
        ),
        if (!_shizukuAvailable)
          TextButton.icon(
            onPressed: _openShizuku,
            icon: const Icon(Icons.open_in_new),
            label: const Text(_openShizukuLabel),
          ),
      ],
    );
  }
}
