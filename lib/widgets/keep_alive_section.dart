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
  static const _title = 'Android 后台保活';
  static const _accessibilityHelp =
      '启用后由 Android 系统绑定 Bettbox 服务；不读取屏幕内容或执行操作。请在系统无障碍设置中手动开启。';
  static const _shizukuTitle = 'Shizuku 看门狗';
  static const _shizukuHelp =
      '授权后仅在 Bettbox VPN/代理运行期间监测服务。需先启动 Shizuku；设备重启后可能需要重新启动服务。';
  static const _disabled = '未开启';
  static const _serverUnavailable = 'Shizuku 服务未运行或未安装';
  static const _shizukuUnsupported = 'Shizuku 版本过旧，请升级到 API 12 或更新版本';
  static const _permissionMissing = '尚未授予 Shizuku 权限';
  static const _waitingForCore = '已启用，等待 VPN/代理启动';
  static const _watchdogActiveLabel = '看门狗运行中';
  static const _watchdogStopped = '看门狗未运行';
  static const _openShizukuLabel = '打开 Shizuku';
  static const _settingsError = '无法打开系统设置';
  static const _shizukuError = '无法启动 Shizuku 看门狗，请检查 Shizuku 状态和授权';

  final KeepAliveBridge _keepAlive = KeepAliveBridge();
  Map<String, Object?> _status = const {};
  bool _loading = true;

  bool get _accessibilityEnabled => _status['accessibilityEnabled'] == true;
  bool get _shizukuEnabled => _status['shizukuEnabled'] == true;
  bool get _shizukuAvailable => _status['shizukuAvailable'] == true;
  bool get _shizukuSupported => _status['shizukuSupported'] == true;
  bool get _shizukuPermissionGranted =>
      _status['shizukuPermissionGranted'] == true;
  bool get _watchdogRunning => _status['watchdogRunning'] == true;
  bool get _coreActive => _status['coreActive'] == true;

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

  Future<void> _openAccessibilitySettings() async {
    try {
      final opened = await _keepAlive.openAccessibilitySettings();
      if (!opened && mounted) context.showSnackBar(_settingsError);
    } catch (error) {
      commonPrint.warn(
        'Open accessibility settings failed: $error',
        module: 'System',
      );
      if (mounted) context.showSnackBar(_settingsError);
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

  String get _shizukuStatus {
    if (!_shizukuEnabled) return _disabled;
    if (!_shizukuAvailable) return _serverUnavailable;
    if (!_shizukuSupported) return _shizukuUnsupported;
    if (!_shizukuPermissionGranted) return _permissionMissing;
    if (!_coreActive) return _waitingForCore;
    return _watchdogRunning ? _watchdogActiveLabel : _watchdogStopped;
  }

  Widget _divider(BuildContext context) => Divider(
    height: 1,
    thickness: 1,
    color: context.colorScheme.outlineVariant.withValues(
      alpha: context.colorScheme.brightness == Brightness.light ? 0.6 : 0.45,
    ),
    indent: 16,
    endIndent: 16,
  );

  @override
  Widget build(BuildContext context) {
    if (_loading) return const SizedBox.shrink();

    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        ListItem.switchItem(
          title: const Text(_title),
          subtitle: const Text(_accessibilityHelp),
          delegate: SwitchDelegate(
            value: _accessibilityEnabled,
            onChanged: (_) => _openAccessibilitySettings(),
          ),
        ),
        _divider(context),
        ListItem.switchItem(
          title: const Text(_shizukuTitle),
          subtitle: Text('$_shizukuHelp\n$_shizukuStatus'),
          delegate: SwitchDelegate(
            value: _shizukuEnabled,
            onChanged: _setShizukuEnabled,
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
