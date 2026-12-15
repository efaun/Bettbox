/**
 * 覆写脚本源作者及仓库：@AIsouler   https://github.com/AIsouler/MyClash 
 * 分流管理自定义图标集：@aaANDkk    https://github.com/aaANDkk/Qure_Style_SVG
 * 自定义分流远程规则集：@appshubcc  https://github.com/appshubcc/bett-rules 
 */

const Compatible_With_Bettbox = { ruleOptionsEnable: true };

const ruleOptionsEnable = {
  '前置代理': true,
  '自动选择': true,
  '手动选择': true,
  '负载均衡(全部)': true,
  '负载均衡(港日台新韩)': true,

  'AI': true,
  'FCM': true,
  'YouTube': true,
  'Google': true,
  'GitHub': true,
  'Microsoft': true,
  'Apple': true,
  'Telegram': true,
  'Steam': true,
  'TikTok': true,
  'Twitter': true,
  'Meta': true,
  'Netflix': true,
  'PikPak': false,
  'Spotify': false,
  'Crypto': true,
  'AdBlock': true,

  '极简国内外分流模式': false,
  '生成地区自动选择组': false,
  '隐藏地区手动选择组': false,
  '分流组添加所有节点': false,
  '生成高低倍率组': false,
  '过滤低倍率节点': false,
  '过滤高倍率节点': false,
  '过滤非地区节点': true,
  '优先连接IPv6节点': false,
  '开启内置规则防截胡': false,
};

// 代理策略组的默认延迟测试地址
const proxyTestUrl = 'http://www.google.com/blank.html';
// 直连策略组的默认延迟测试地址
const directTestUrl = 'http://wifi.vivo.com.cn/blank.html';

// 用于解析国内与直连域名以及节点自身的域名，默认加密
const chinaDNS = ['https://223.5.5.5/dns-query#DIRECT', 'https://doh.pub/dns-query#DIRECT'];
// 指定策略组查询，未命中分流规则的域名经默认代理兜底
const policyDNS = (group) => [`tcp://1.1.1.1#${group}`, `8.8.8.8#${group}`];
const groupDNS = (servers, group) => servers.map((server) => server.replace(/#.*$/, `#${encodeURIComponent(group)}`));
// 用于解析其他的 DNS 服务器域名，支持纯IP，无故勿动
const defaultDNS = ['223.6.6.6#DIRECT', '119.29.29.29#DIRECT'];

// 可选 NTP 时间同步服务器
const ntpServer = 'ntp.aliyun.com';

const presetHosts = {
  // 解决国行 Play 商店可能无法下载的问题
  'services.googleapis.cn': 'services.googleapis.com',

  'dns.alidns.com': ['223.5.5.5', '223.6.6.6', '2400:3200::1', '2400:3200:baba::1'],
  'doh.pub': ['120.53.53.53', '1.12.12.12', '2402:4e00:1::', '2402:4e00::'],
};

const prefixRules = [
  'RULE-SET,private,DIRECT',
  'RULE-SET,private_ip,DIRECT,no-resolve',
];

const directRules = [
  'RULE-SET,geolocation-cn,直连',
  'RULE-SET,microsoft_cn,直连',
  'RULE-SET,games_cn,直连',
  'RULE-SET,games_download_cn,直连',
  'RULE-SET,apple_cn,直连',
  'RULE-SET,nvidia_cn,直连',
  'RULE-SET,synology,直连',
  // 'RULE-SET,google_cn,直连',
];
const cnIpRules = ['RULE-SET,cn_ip,直连', 'RULE-SET,private_ip,DIRECT'];

const excludeFilter =
  /群|返利|循环|官网|客服|网站|网址|获取|订阅|流量|到期|机场|下次|版本|官址|备用|过期|已用|联系|邮箱|工单|贩卖|通知|倒卖|防止|国内|地址|频道|电报|无法|说明|提示|访问|支持|教程|关注|更新|作者|加入|超时|收藏|优惠|福利|邀请|好友|失联|选择|剩余|公益|发布|DIZTNA|通路|登录|禁止|定时|渠道|牢记|永久|余额|阁下|本站|刷新|导航|建议|重置|以下|过滤|⚠️|@|t\.me\/\+|\bexpire\b|\bhttps?:\/\/|\.com|\btraffic\b/iu;

const ruleSetBaseUrl = 'https://cdn.jsdelivr.net/gh/appshubcc/bett-rules@meta/geo/';
const iconBaseUrl = 'https://cdn.jsdelivr.net/gh/appshubcc/Qure_Style_SVG@main/icon/svg/';

const regionDefinitions = [
  {
    name: '香港',
    flag: '🇭🇰',
    regex: /🇭🇰|香港|(?<![A-Za-z])HKG?(?![A-Za-z])|hong\s*kong/i,
    icon: `${iconBaseUrl}flag/Hong_Kong.svg`,
    default: true,
  },
  {
    name: '日本',
    flag: '🇯🇵',
    regex: /🇯🇵|日本|东京|大阪|京都|(?<![A-Za-z])JPN?(?![A-Za-z])|japan/i,
    icon: `${iconBaseUrl}flag/Japan.svg`,
    default: true,
  },
  {
    name: '美国',
    flag: '🇺🇸',
    regex: /🇺🇸|美国|纽约|洛杉矶|旧金山|芝加哥|休斯顿|迈阿密|西雅图|波士顿|华盛顿|拉斯维加斯|圣何塞|(?<![A-Za-z])USA?(?![A-Za-z])|america|united\s*states/i,
    icon: `${iconBaseUrl}flag/United_States.svg`,
    default: true,
  },
  {
    name: '新加坡',
    flag: '🇸🇬',
    regex: /🇸🇬|新加坡|狮城|(?<![A-Za-z])SGP?(?![A-Za-z])|singapore/i,
    icon: `${iconBaseUrl}flag/Singapore.svg`,
    default: true,
  },
  {
    name: '台湾',
    flag: '🇹🇼',
    regex: /🇹🇼|台湾|台北|高雄|(?<![A-Za-z])TWN?(?![A-Za-z])|taiwan/i,
    icon: `${iconBaseUrl}flag/China_Taiwan.svg`,
    default: true,
  },
  {
    name: '韩国',
    flag: '🇰🇷',
    regex: /🇰🇷|(?<!北)(?:韩国|南韩)|首尔|汉城|仁川|春川|釜山|大邱|大田|光州|济州|(?<![A-Za-z])(?:KR|KOR|ICN|(?i:(?<!north\s*)korean?|seoul|incheon|chuncheon|busan|pusan|jeju))(?![A-Za-z])/,
    icon: `${iconBaseUrl}flag/South_Korea.svg`,
    default: false,
  },
];

const hkJpTwSgKrRegionNames = new Set(['香港', '日本', '台湾', '新加坡', '韩国']);
const hkJpTwSgKrRegions = regionDefinitions.filter((region) => hkJpTwSgKrRegionNames.has(region.name));

const rateRegionDefinitions = [
  {
    name: '低倍率节点',
    regex: /^(?!.*(?:剩|期)).*(?:(?<![\d.])0(?:\.[0-5]|[*×✕✖⨯⨉倍]|x(?![A-Za-z])))|(?:(?:[*×✕✖⨯⨉]|(?<![A-Za-z])x)0(?:\.[0-5]\d*)?(?![\d.]))|^(?!.*(?:客户端|软件)).*下载|低倍|免费|(?<![A-Za-z])free(?![A-Za-z])/i,
    icon: `${iconBaseUrl}common/Available.svg`,
    rate: true,
  },
  {
    name: '高倍率节点',
    regex: /(?:(?:[*×✕✖⨯⨉]|(?<![A-Za-z])x)(?:[2-9]\d*|[1-9]\d+)(?:\.\d+)?)|(?:(?<![\d.])(?:[2-9]\d*|[1-9]\d+)(?:\.\d+)?(?:倍|[*×✕✖⨯⨉]|x(?![A-Za-z])))/i,
    icon: `${iconBaseUrl}common/Airport.svg`,
    rate: true,
  },
];

const directDnsRuleProviders = directRules
  .map((rule) => rule.split(',')[1])
  .filter((provider) => provider !== 'games_download_cn');
const directDnsPolicies = new Map(directDnsRuleProviders.map((provider) => [`RULE-SET,${provider},直连`, [[provider, chinaDNS]]]));

const udpOptionalProxyTypes = new Set([
  'ss',
  'ssr',
  'socks5',
  'vmess',
  'vless',
  'trojan',
  'wireguard',
  'gost-relay',
  'mieru',
  'anytls',
  'masque',
  'trusttunnel',
  'tailscale',
  'zerotier',
  'easytier',
]);

const directProxies = [
  {
    name: '🇨🇳 直连 | IPv4优先',
    type: 'direct',
    'ip-version': 'ipv4-prefer',
  },
  {
    name: '🇨🇳 直连 | IPv6优先',
    type: 'direct',
    'ip-version': 'ipv6-prefer',
  },
];

const customRegionDefinitions =
  typeof bettboxCustomRegions !== 'undefined' && Array.isArray(bettboxCustomRegions)
    ? bettboxCustomRegions
      .filter((r) => r && typeof r.name === 'string' && typeof r.regex === 'string')
      .map((r) => {
        let reg;
        try {
          const match = r.regex.match(/^\/(.+)\/([a-z]*)$/i);
          const source = match ? match[1] : r.regex.trim();
          if (!source) throw new SyntaxError('empty pattern');
          reg = new RegExp(source, `${match ? match[2].replace(/[gyi]/gi, '') : ''}i`);
        } catch {
          reg = new RegExp(RegExp.escape(r.name), 'i');
        }
        return {
          name: r.name,
          regex: reg,
          icon: typeof r.icon === 'string' && r.icon ? r.icon : `${iconBaseUrl}common/Airport.svg`,
        };
      })
    : [];

const allAvailableRegions = [...regionDefinitions, ...customRegionDefinitions];

const enabledRegionNames =
  typeof bettboxRegions !== 'undefined' && Array.isArray(bettboxRegions) ? new Set(bettboxRegions) : null;
const activeRegionDefinitions = allAvailableRegions.filter((region) =>
  enabledRegionNames ? enabledRegionNames.has(region.name) : region.default,
);

const allRegionDefinitions = [...activeRegionDefinitions, ...rateRegionDefinitions];

const ruleProviderCommonDomain = {
  type: 'http',
  format: 'mrs',
  interval: 86400,
  behavior: 'domain',
};
const ruleProviderCommonIpcidr = {
  type: 'http',
  format: 'mrs',
  interval: 86400,
  behavior: 'ipcidr',
};

const geosite = (file, path = file) => ({
  ...ruleProviderCommonDomain,
  url: `${ruleSetBaseUrl}geosite/${file}.mrs`,
  path: `./ruleset/${path}.mrs`,
  'path-in-bundle': `geo/geosite/${file}.mrs`,
});
const geoip = (file) => ({
  ...ruleProviderCommonIpcidr,
  url: `${ruleSetBaseUrl}geoip/${file}.mrs`,
  path: `./ruleset/${file}_ip.mrs`,
  'path-in-bundle': `geo/geoip/${file}.mrs`,
});

const baseRuleProviders = {
  private: geosite('private'),
  private_ip: geoip('private'),
  games_cn: geosite('category-games@cn'),
  games_download_cn: geosite('category-game-platforms-download@cn'),
  apple_cn: geosite('apple@cn'),
  nvidia_cn: geosite('nvidia@cn'),
  synology: geosite('synology'),
  ...(directRules.some((r) => r.includes(',google_cn,')) && { google_cn: geosite('google@cn') }),
  microsoft_cn: geosite('microsoft@cn'),
  'geolocation-cn': geosite('geolocation-cn'),
  cn_ip: geoip('cn'),
  'geolocation-!cn': geosite('geolocation-!cn'),
  fakeip_filter: geosite('fakeip-filter'),
  connectcheck: geosite('connectivity-check'),
  cn: geosite('cn'),
  douyin: geosite('douyin'),
};

const groupBaseOption = {
  url: proxyTestUrl,
  'max-failed-times': 3,
  'empty-fallback': 'REJECT',
};

const selectBaseOption = {
  ...groupBaseOption,
  type: 'select',
};

const urlTestBaseOption = {
  ...groupBaseOption,
  type: 'url-test',
  interval: 600,
  lazy: true,
  tolerance: 50,
  'exclude-type': 'DIRECT',
  icon: `${iconBaseUrl}common/Auto.svg`,
};

const loadBalanceBaseOption = {
  ...groupBaseOption,
  type: 'load-balance',
  strategy: 'round-robin',
  interval: 600,
  lazy: true,
  'exclude-type': 'DIRECT',
  icon: `${iconBaseUrl}common/Available.svg`,
  hidden: true,
};

const baseGroups = [
  {
    name: '前置代理',
    baseOption: selectBaseOption,
    includeAll: true,
    icon: `${iconBaseUrl}common/Airport.svg`,
  },
  {
    name: '自动选择',
    baseOption: urlTestBaseOption,
    includeAll: true,
    icon: `${iconBaseUrl}common/Auto.svg`,
  },
  {
    name: '手动选择',
    baseOption: selectBaseOption,
    includeAll: true,
    icon: `${iconBaseUrl}common/Static.svg`,
  },
  {
    name: '负载均衡(全部)',
    baseOption: loadBalanceBaseOption,
    includeAll: true,
    icon: `${iconBaseUrl}common/Available.svg`,
  },
  {
    name: '负载均衡(港日台新韩)',
    baseOption: loadBalanceBaseOption,
    filterRegions: hkJpTwSgKrRegions,
    icon: `${iconBaseUrl}common/Available.svg`,
  },
];

const rejectGroupProxies = ['REJECT', 'PASS', '直连', '默认代理'];
const nonHkRegionPriority = ['美国', '台湾', '新加坡', '日本'];

const createService = (name, set, { file = set, ip, icon = name, ...options } = {}) => ({
  name,
  baseOption: selectBaseOption,
  ...options,
  providers: {
    [set]: geosite(file, set),
    ...(ip && { [`${ip}_ip`]: geoip(ip) }),
  },
  icon: `${iconBaseUrl}common/${icon}.svg`,
  rules: [`RULE-SET,${set},${name}`],
  ...(!options.direct && !options.reject && { dns: [[set, policyDNS(name)]] }),
  ...(ip && { ipRules: [`RULE-SET,${ip}_ip,${name}`] }),
});

const serviceConfigs = [
  ...baseGroups,
  createService('AI', 'ai', {
    file: 'category-ai-!cn',
    ip: 'openai',
    icon: 'Anthropic',
    defaultSelected: nonHkRegionPriority,
  }),
  createService('YouTube', 'youtube'),
  createService('FCM', 'googlefcm', { direct: true, defaultSelected: '直连' }),
  createService('Google', 'google', { ip: 'google', defaultSelected: nonHkRegionPriority }),
  createService('Telegram', 'telegram', { ip: 'telegram' }),
  createService('GitHub', 'github'),
  createService('Microsoft', 'microsoft', { ip: 'microsoft', direct: true }),
  createService('Apple', 'apple', { ip: 'apple', direct: true }),
  createService('Steam', 'steam', { ip: 'steam', direct: true }),
  createService('TikTok', 'tiktok', { ip: 'tiktok', defaultSelected: '日本' }),
  createService('Twitter', 'twitter', { ip: 'twitter' }),
  createService('Meta', 'meta', { ip: 'facebook' }),
  createService('Netflix', 'netflix', { ip: 'netflix' }),
  createService('PikPak', 'pikpak', { direct: true }),
  createService('Spotify', 'spotify', { ip: 'spotify', direct: true }),
  createService('Crypto', 'cryptocurrency', {
    file: 'category-cryptocurrency',
    icon: 'Bitcoin',
    defaultSelected: '日本',
  }),
  createService('AdBlock', 'category-ads', { reject: true, priority: true }),
];

/**
 * 适配 Bettbox 策略组开关
 * 声明属于策略组的开关：基础策略组与全部分流策略组
 */
Compatible_With_Bettbox.policyGroupOptions = serviceConfigs.map((svc) => svc.name);

const customRoutes = typeof bettboxRoutes !== 'undefined' && Array.isArray(bettboxRoutes) ? bettboxRoutes : [];
const groupOrder = typeof bettboxOrder !== 'undefined' && Array.isArray(bettboxOrder) ? bettboxOrder : [];
const builtinRuleDeps = [
  ['AI', 'Google'],
  ['AI', 'Microsoft'],
  ['YouTube', 'Google'],
  ['FCM', 'Google'],
  ['GitHub', 'Microsoft'],
];
const customRuleDeps =
  typeof bettboxRuleDeps !== 'undefined' && Array.isArray(bettboxRuleDeps) ? bettboxRuleDeps : [];
const allRuleDeps = [
  ...(ruleOptionsEnable.开启内置规则防截胡 ? builtinRuleDeps : []),
  ...customRuleDeps,
];
const builtInReservedNames = [
  'GLOBAL',
  'DIRECT',
  'REJECT',
  'REJECT-DROP',
  'PASS',
  'PASS-RULE',
  'COMPATIBLE',
  '默认代理',
  '直连',
  '其他节点',
  '其他节点-自动选择',
  ...serviceConfigs.map((svc) => svc.name),
  ...allRegionDefinitions.flatMap((region) => [region.name, `${region.name}-自动选择`, `${region.name}-负载均衡`]),
  ...directProxies.map((p) => p.name),
];

/**
 * 零宽/不可见字符：部分机场会在节点名中逐字符插入（如 H\u200BK），打断地区、倍率等正则匹配。
 * 保留三类有语义的字符：ZWNJ/ZWJ（连字与 emoji 组合）、变体选择符（emoji 呈现）、
 * 标签字符（英格兰、苏格兰等地区旗帜）。
 */
const invisibleCharsRegex =
  /[\p{Default_Ignorable_Code_Point}--[\u200C\u200D\uFE00-\uFE0F\u{E0020}-\u{E007F}\u{E0100}-\u{E01EF}]]/gv;

function toMatchableName(name) {
  return typeof name === 'string' ? name.replace(invisibleCharsRegex, '') : name;
}

function getProxiesByRegions(proxies, regions) {
  return proxies
    .filter((proxy) => {
      const matchableName = toMatchableName(proxy.name);
      return regions.some((region) => region.regex.test(matchableName));
    })
    .map((proxy) => proxy.name);
}

/**
 * 节点匹配缓存，避免重复执行正则
 */
let matchRegions = activeRegionDefinitions;
const regionMatchCache = new Map();
function getMatchedRegions(proxyName) {
  return regionMatchCache.getOrInsertComputed(proxyName, () => {
    const name = toMatchableName(proxyName);
    return matchRegions.filter((region) => region.regex.test(name));
  });
}

const userNodeNames =
  typeof bettboxNodeNames !== 'undefined' && Array.isArray(bettboxNodeNames)
    ? bettboxNodeNames.filter((name) => typeof name === 'string' && name)
    : [];

Compatible_With_Bettbox.nodeRegions = Object.fromEntries(
  userNodeNames.map((name) => [name, getMatchedRegions(name).map((region) => region.name)]),
);

/**
 * 标准化节点名称：补全地区国旗、折叠多余空格
 */
const flagRegex = /\p{RGI_Emoji_Flag_Sequence}/v;
function normalizeProxyName(name, matchedRegions) {
  const flag = name.match(flagRegex)?.[0];
  const nameWithoutFlag = (flag ? name.replace(flag, '') : name).replace(/\s+/g, ' ').trim();
  const regionFlag = flag || matchedRegions.find((region) => region.flag)?.flag;
  if (!regionFlag) return nameWithoutFlag;
  return nameWithoutFlag ? `${regionFlag} ${nameWithoutFlag}` : regionFlag;
}

/**
 * 解析 dialer-proxy 目标：跟随节点重命名，保留前置代理组，单成员策略组展开为其成员，无法确定唯一目标时返回 null
 */
function resolveDialerTarget(target, renameMap, proxyNames, singleMembers, frontProxyEnabled) {
  const seen = new Set();
  let current = target;
  while (current != null && !seen.has(current)) {
    seen.add(current);
    if (frontProxyEnabled && current === '前置代理') return '前置代理';
    if (renameMap.has(current)) return renameMap.get(current);
    if (proxyNames.has(current)) return current;
    current = singleMembers.get(current);
  }
  return null;
}

/**
 * 修复 dialer-proxy 引用：目标无法解析时返回 null，由调用方剔除该节点，避免中转失效后直连
 */
function fixDialerProxy(proxy, renameMap, proxyNames, singleMembers, frontProxyEnabled) {
  if (proxy['dialer-proxy'] == null || proxy['dialer-proxy'] === '') return proxy;
  const target = resolveDialerTarget(
    String(proxy['dialer-proxy']),
    renameMap,
    proxyNames,
    singleMembers,
    frontProxyEnabled,
  );
  if (target === null) return null;
  return target === proxy['dialer-proxy'] ? proxy : { ...proxy, 'dialer-proxy': target };
}

/**
 * 过滤并标准化节点：剔除内置与信息节点、按配置过滤、去重并修复 dialer-proxy，无节点时抛错
 */
function filterAndNormalizeProxies(config) {
  regionMatchCache.clear();
  matchRegions = ruleOptionsEnable.生成高低倍率组 ? allRegionDefinitions : activeRegionDefinitions;

  const lowRateRegex = ruleOptionsEnable.过滤低倍率节点 ? rateRegionDefinitions[0].regex : null;
  const highRateRegex = ruleOptionsEnable.过滤高倍率节点 ? rateRegionDefinitions[1].regex : null;
  const filterNonRegionProxiesEnabled = ruleOptionsEnable.过滤非地区节点;
  const preferIpv6 = ruleOptionsEnable.优先连接IPv6节点;
  const frontProxyEnabled = !ruleOptionsEnable.极简国内外分流模式 && ruleOptionsEnable.前置代理;

  const reservedProxyNames = new Set([
    ...builtInReservedNames,
    ...customRoutes
      .filter((route) => route && typeof route.name === 'string' && Array.isArray(route.sets) && route.sets.length > 0)
      .map((route) => route.name),
  ]);
  const renameMap = new Map();
  const rawNames = new Set();
  const proxyNames = new Set();
  const proxies = [];

  for (const proxy of Array.isArray(config.proxies) ? config.proxies : []) {
    if (!proxy || typeof proxy !== 'object' || proxy.name == null) continue;
    const type = String(proxy.type ?? '').toLowerCase();
    const rawName = String(proxy.name);
    if (type === 'direct' || type === 'reject' || type === 'rematch' || rawNames.has(rawName)) continue;

    const matchableName = toMatchableName(rawName);
    if (lowRateRegex?.test(matchableName) || highRateRegex?.test(matchableName)) continue;
    const matchedRegions = matchRegions.filter((region) => region.regex.test(matchableName));
    const isRegionProxy = matchedRegions.some((region) => !region.rate);
    if (filterNonRegionProxiesEnabled && !isRegionProxy && excludeFilter.test(matchableName)) continue;
    rawNames.add(rawName);

    const baseName = normalizeProxyName(rawName, matchedRegions) || '节点';
    let name = baseName;
    for (let index = 2; proxyNames.has(name) || reservedProxyNames.has(name); index++) {
      name = `${baseName} ${index}`;
    }
    if (name !== rawName) renameMap.set(rawName, name);
    regionMatchCache.set(name, matchedRegions);
    proxyNames.add(name);

    const needsUdp =
      proxy.udp == null &&
      ((udpOptionalProxyTypes.has(type) &&
        !(type === 'masque' && String(proxy.network ?? '').toLowerCase() === 'h3-l4proxy')) ||
        (type === 'snell' && Number(proxy.version) >= 3));
    const needsIpv6 = preferIpv6 && proxy['ip-version'] !== 'ipv6-prefer';
    proxies.push(
      name !== proxy.name || needsUdp || needsIpv6
        ? {
          ...proxy,
          name,
          ...(needsUdp && { udp: true }),
          ...(needsIpv6 && { 'ip-version': 'ipv6-prefer' }),
        }
        : proxy,
    );
  }

  let filteredProxies = proxies;
  if (proxies.some((proxy) => proxy['dialer-proxy'] != null && proxy['dialer-proxy'] !== '')) {
    const singleMembers = new Map(
      (Array.isArray(config['proxy-groups']) ? config['proxy-groups'] : [])
        .filter((group) => group && group.name != null && Array.isArray(group.proxies))
        .map((group) => [String(group.name), group.proxies.length === 1 ? String(group.proxies[0]) : null]),
    );
    filteredProxies = proxies
      .map((proxy) => fixDialerProxy(proxy, renameMap, proxyNames, singleMembers, frontProxyEnabled))
      .filter(Boolean);
    for (; ;) {
      const names = new Set(filteredProxies.map((proxy) => proxy.name));
      const next = filteredProxies.filter(
        (proxy) =>
          !proxy['dialer-proxy'] ||
          (frontProxyEnabled && proxy['dialer-proxy'] === '前置代理') ||
          names.has(proxy['dialer-proxy']),
      );
      if (next.length === filteredProxies.length) break;
      filteredProxies = next;
    }
  }

  if (!filteredProxies.length) {
    throw new Error('配置文件中未找到任何代理节点');
  }
  return filteredProxies;
}

/**
 * 收集已依赖「前置代理」的节点集合，避免再放入「前置代理 / 自动选择 / 负载均衡」形成循环依赖
 */
function getFrontProxyExcludedSet(filteredProxies) {
  if (ruleOptionsEnable.极简国内外分流模式 || !ruleOptionsEnable.前置代理) return new Set();
  const dialerMap = new Map(
    filteredProxies.filter((p) => p['dialer-proxy']).map((p) => [p.name, p['dialer-proxy']]),
  );
  if (!dialerMap.size) return new Set();
  const excluded = new Set();
  for (const name of dialerMap.keys()) {
    const seen = new Set();
    let cur = dialerMap.get(name);
    while (cur && !seen.has(cur)) {
      if (cur === '前置代理') {
        excluded.add(name);
        break;
      }
      seen.add(cur);
      cur = dialerMap.get(cur);
    }
  }
  return excluded;
}

/**
 * 构建地区策略组，可附带自动选择组
 */
function createRegionGroup(name, icon, proxies, userNodes) {
  const hideManualSelectGroupEnabled = ruleOptionsEnable.隐藏地区手动选择组;
  const generateRegionAutoSelectEnabled = ruleOptionsEnable.生成地区自动选择组 || hideManualSelectGroupEnabled;
  const region = userNodes ? { 'x-region': name } : {};
  const regionNodes = userNodes?.length ? { 'x-region-nodes': userNodes } : {};
  const urlTestName = `${name}-自动选择`;

  return [
    ...(generateRegionAutoSelectEnabled ? [{ ...urlTestBaseOption, name: urlTestName, ...region, proxies }] : []),
    {
      ...selectBaseOption,
      name,
      icon,
      ...region,
      ...regionNodes,
      proxies: generateRegionAutoSelectEnabled ? [urlTestName, ...proxies] : proxies,
      hidden: hideManualSelectGroupEnabled,
    },
  ];
}

/**
 * 将节点按地区/倍率归类，构建地区策略组、地区负载均衡组、倍率策略组与「其他节点」组
 */
function buildRegionGroups(filteredProxies, frontProxyExcluded = new Set()) {
  const regionGroups = Object.fromEntries(matchRegions.map(({ name }) => [name, []]));
  const otherProxies = [];

  for (const proxy of filteredProxies) {
    const matchedRegions = getMatchedRegions(proxy.name);
    for (const region of matchedRegions) regionGroups[region.name].push(proxy.name);
    if (!matchedRegions.some((region) => !region.rate)) otherProxies.push(proxy.name);
  }

  const userRegionNodes = (name) =>
    userNodeNames.filter((node) => Compatible_With_Bettbox.nodeRegions[node].includes(name));

  const regionDefs = [
    ...matchRegions.filter((r) => regionGroups[r.name].length > 0 || userRegionNodes(r.name).length > 0),
    ...(otherProxies.length > 0
      ? [{ name: '其他节点', icon: `${iconBaseUrl}common/WorldMap.svg`, other: true }]
      : []),
  ];

  const sortedRegionDefs = sortByGroupOrder(regionDefs);
  const regionSelectGroups = sortedRegionDefs.flatMap((r) =>
    r.other
      ? createRegionGroup(r.name, r.icon, otherProxies)
      : createRegionGroup(r.name, r.icon, regionGroups[r.name], r.rate ? undefined : userRegionNodes(r.name)),
  );
  const regionLoadBalanceGroups = sortedRegionDefs
    .filter((r) => !r.rate && !r.other)
    .map((r) => ({
      ...loadBalanceBaseOption,
      name: `${r.name}-负载均衡`,
      icon: r.icon,
      'x-region': r.name,
      proxies: regionGroups[r.name].filter((name) => !frontProxyExcluded.has(name)),
    }))
    .filter((g) => g.proxies.length > 0);

  return { regionSelectGroups, regionLoadBalanceGroups };
}

/**
 * 构建用户自定义分流策略组与规则集
 */
function buildCustomServices(reservedNames) {
  if (!customRoutes.length) return [];

  const knownProviders = { ...baseRuleProviders };
  for (const svc of serviceConfigs) Object.assign(knownProviders, svc.providers || {});
  const providerByUrl = new Map(Object.entries(knownProviders).map(([name, provider]) => [provider.url, name]));
  const services = [];

  for (const route of customRoutes) {
    if (!route || typeof route.name !== 'string' || reservedNames.has(route.name) || !Array.isArray(route.sets)) continue;

    const providers = {};
    const rules = [];
    const ipRules = [];
    const dns = [];
    for (const set of route.sets) {
      if (!set || typeof set.tag !== 'string') continue;

      const ipcidr = set.type === 'geoip';
      const kind = ipcidr ? 'geoip' : 'geosite';
      const local = typeof set.path === 'string';
      const bundled = !local && typeof set.url !== 'string';
      const url = local ? set.path : bundled ? `${ruleSetBaseUrl}${kind}/${set.tag}.mrs` : set.url;
      const format = !bundled && ['yaml', 'text'].includes(set.format) ? set.format : 'mrs';
      const ext = format === 'text' ? 'list' : format;
      let providerName = providerByUrl.get(url);
      if (!providerName) {
        providerName = ipcidr ? `${set.tag}_ip` : set.tag;
        while (knownProviders[providerName]) providerName = `${providerName}_`;
        knownProviders[providerName] = {
          ...(ipcidr ? ruleProviderCommonIpcidr : ruleProviderCommonDomain),
          ...(local ? { type: 'file' } : { url }),
          format,
          path: local ? set.path : `./ruleset/${kind}/${set.tag}.${ext}`,
          ...(bundled && { 'path-in-bundle': `geo/${kind}/${set.tag}.mrs` }),
        };
        providerByUrl.set(url, providerName);
      }
      providers[providerName] = knownProviders[providerName];
      (ipcidr ? ipRules : rules).push(`RULE-SET,${providerName},${route.name}`);
      if (set.cn === true && !/[&=]/.test(route.name)) dns.push([providerName, groupDNS(chinaDNS, route.name)]);
    }
    if (!rules.length && !ipRules.length) continue;

    reservedNames.add(route.name);
    const reject = route.target === 'REJECT';
    services.push({
      name: route.name,
      baseOption: selectBaseOption,
      direct: true,
      reject,
      ...(!reject && typeof route.target === 'string' && { defaultSelected: route.target }),
      ...(typeof route.icon === 'string' && route.icon && { icon: route.icon }),
      providers,
      rules,
      ipRules,
      dns,
    });
  }

  return services;
}

const baseGroupNameSet = new Set(baseGroups.map((svc) => svc.name));

/**
 * 按用户保存的策略组顺序排序，未在顺序中的策略组紧随前一项之后
 */
const groupOrderKeys = (() => {
  if (!groupOrder.length) return null;

  const appServiceNames = serviceConfigs
    .filter((svc) => !baseGroupNameSet.has(svc.name))
    .map((svc) => svc.name);
  const anchorIndex = appServiceNames.indexOf('AdBlock');
  appServiceNames.splice(
    anchorIndex < 0 ? appServiceNames.length : anchorIndex,
    0,
    ...customRoutes.map((route) => route?.name).filter((name) => typeof name === 'string'),
  );

  const regionNames = [...allRegionDefinitions.map((region) => region.name), '其他节点'];
  const regionLbNames = allAvailableRegions.map((region) => `${region.name}-负载均衡`);
  const regionLbNameSet = new Set(regionLbNames);
  const prefixNames = [
    '前置代理',
    '自动选择',
    '手动选择',
    ...regionNames,
    '负载均衡(全部)',
    '负载均衡(港日台新韩)',
  ];
  const regionLbStartIndex = prefixNames.length;
  const names = [...prefixNames, ...regionLbNames, ...appServiceNames];

  const rank = new Map(groupOrder.map((name, index) => [name, index]));
  const keys = new Map();
  let last = -1;
  names.forEach((name, index) => {
    const order = rank.get(name);
    if (order !== undefined && name !== '其他节点') last = order;
    if (regionLbNameSet.has(name)) {
      const regionName = name.slice(0, -'-负载均衡'.length);
      const subOrder = rank.get(regionName) ?? groupOrder.length + index;
      keys.getOrInsert(name, [order ?? last + 0.5, regionLbStartIndex + subOrder]);
    } else {
      keys.getOrInsert(name, [order ?? last + 0.5, index]);
    }
  });

  const directOrder = rank.get('直连') ?? Math.max(-1, ...appServiceNames.map((name) => rank.get(name) ?? -1)) + 0.75;
  keys.set('直连', [directOrder, names.length]);

  return keys;
})();

function sortByGroupOrder(services) {
  if (!groupOrderKeys) return services;

  const keyOf = (name) =>
    groupOrderKeys.get(name) ?? groupOrderKeys.get(name.replace(/-自动选择$/, '')) ?? [Infinity, Infinity];
  return services.toSorted((a, b) => {
    const [a0, a1] = keyOf(a.name);
    const [b0, b1] = keyOf(b.name);
    return a0 - b0 || a1 - b1 || 0;
  });
}

function sortRuleServices(services) {
  if (services.length <= 1) return services;

  const indexByName = new Map(services.map((svc, index) => [svc.name, index]));
  const adj = Array.from({ length: services.length }, () => new Set());
  const indegree = new Array(services.length).fill(0);

  for (const dep of allRuleDeps) {
    if (!Array.isArray(dep) || dep.length < 2) continue;
    const from = indexByName.get(dep[0]);
    const to = indexByName.get(dep[1]);
    if (from === undefined || to === undefined || from === to || adj[from].has(to)) continue;
    adj[from].add(to);
    indegree[to]++;
  }

  const priority = Array.from({ length: services.length }, (_, index) => index);
  for (let pass = 0; pass < services.length; pass++) {
    let changed = false;
    for (let u = 0; u < services.length; u++) {
      for (const v of adj[u]) {
        if (priority[v] < priority[u]) {
          priority[u] = priority[v];
          changed = true;
        }
      }
    }
    if (!changed) break;
  }

  const placed = new Array(services.length).fill(false);
  const result = [];
  for (let count = 0; count < services.length; count++) {
    let next = -1;
    for (let i = 0; i < services.length; i++) {
      if (!placed[i] && indegree[i] === 0) {
        if (next === -1 || priority[i] < priority[next]) next = i;
      }
    }
    if (next === -1) {
      for (let i = 0; i < services.length; i++) {
        if (!placed[i] && (next === -1 || priority[i] < priority[next])) next = i;
      }
    }
    placed[next] = true;
    result.push(services[next]);
    for (const target of adj[next]) {
      indegree[target]--;
    }
  }
  return result;
}

const createDirectGroup = (hidden) => ({
  ...selectBaseOption,
  name: '直连',
  url: directTestUrl,
  'default-selected': '🇨🇳 直连 | IPv4优先',
  proxies: directProxies.map((p) => p.name),
  icon: `${iconBaseUrl}flag/China.svg`,
  hidden,
});

/**
 * 构建基础与分流策略组、规则集，并汇总分流规则
 */
function buildFunctionalGroups(
  filteredProxies,
  { regionSelectGroups, regionLoadBalanceGroups },
  frontProxyExcluded = new Set(),
) {
  const allProxiesNames = filteredProxies.map((p) => p.name);
  const priorityRules = [];
  const dnsPolicies = [];
  const finalRuleProviders = { ...baseRuleProviders };

  if (ruleOptionsEnable.极简国内外分流模式) {
    const autoSelectGroupEnabled = ruleOptionsEnable.自动选择;
    const lbAllEnabled = ruleOptionsEnable['负载均衡(全部)'];
    const hkJpTwSgKrProxies = ruleOptionsEnable['负载均衡(港日台新韩)']
      ? getProxiesByRegions(filteredProxies, hkJpTwSgKrRegions)
      : [];
    const lbHkJpTwSgKrEnabled = hkJpTwSgKrProxies.length > 0;
    const adBlockService = ruleOptionsEnable.AdBlock ? serviceConfigs.find((svc) => svc.priority) : null;
    if (adBlockService) {
      priorityRules.push(...adBlockService.rules);
      Object.assign(finalRuleProviders, adBlockService.providers);
    }

    const minimalExtraNames = [
      ...(autoSelectGroupEnabled ? ['自动选择'] : []),
      ...(lbAllEnabled ? ['负载均衡(全部)'] : []),
      ...(lbHkJpTwSgKrEnabled ? ['负载均衡(港日台新韩)'] : []),
    ];

    const orderedGroups = [
      {
        ...selectBaseOption,
        name: '默认代理',
        proxies: [...allProxiesNames, ...minimalExtraNames],
        icon: `${iconBaseUrl}common/Proxy.svg`,
      },
      ...(autoSelectGroupEnabled
        ? [{ ...urlTestBaseOption, name: '自动选择', proxies: allProxiesNames }]
        : []),
      ...(lbAllEnabled
        ? [{ ...loadBalanceBaseOption, name: '负载均衡(全部)', proxies: allProxiesNames }]
        : []),
      ...(lbHkJpTwSgKrEnabled
        ? [{ ...loadBalanceBaseOption, name: '负载均衡(港日台新韩)', proxies: hkJpTwSgKrProxies }]
        : []),
      ...(adBlockService
        ? [{ ...adBlockService.baseOption, name: adBlockService.name, icon: adBlockService.icon, proxies: rejectGroupProxies }]
        : []),
      createDirectGroup(true),
    ];
    return { orderedGroups, functionalRules: directRules, functionalIpRules: cnIpRules, priorityRules, dnsPolicies, finalRuleProviders };
  }

  const groupNamesOfSelect = regionSelectGroups.filter((g) => g.type === 'select').map((g) => g.name);
  const regionLbGroupNames = regionLoadBalanceGroups.map((g) => g.name);
  const reservedNames = new Set([...builtInReservedNames, ...allProxiesNames]);
  const builtinServices = serviceConfigs.filter((svc) => ruleOptionsEnable[svc.name]);

  const baseEligibleProxies = filteredProxies.filter((p) => !frontProxyExcluded.has(p.name));
  const baseEligibleNames = baseEligibleProxies.map((p) => p.name);

  const autoSelectGroups = [];
  const manualGroups = [];
  const lbBaseGroups = [];
  let frontProxySvc = null;

  for (const svc of builtinServices) {
    if (!baseGroupNameSet.has(svc.name)) continue;
    if (svc.name === '前置代理') {
      frontProxySvc = svc;
      continue;
    }
    const proxies =
      svc.name === '手动选择'
        ? allProxiesNames
        : svc.includeAll
          ? baseEligibleNames
          : svc.filterRegions
            ? getProxiesByRegions(baseEligibleProxies, svc.filterRegions)
            : [];
    if (!proxies.length) continue;
    const group = {
      ...svc.baseOption,
      name: svc.name,
      ...(svc.icon && { icon: svc.icon }),
      proxies,
    };
    if (svc.name === '自动选择') {
      autoSelectGroups.push(group);
    } else if (svc.name === '手动选择') {
      manualGroups.push(group);
    } else {
      lbBaseGroups.push(group);
    }
  }

  const autoSelectGroupNames = autoSelectGroups.map((g) => g.name);
  const manualGroupNames = manualGroups.map((g) => g.name);
  const lbBaseGroupNames = lbBaseGroups.map((g) => g.name);

  // 「前置代理」包含自动选择、负载均衡组、普通节点与直连组（不嵌套默认代理/手动选择/地区组/规则组）
  const frontProxyGroups = frontProxySvc
    ? [
        {
          ...frontProxySvc.baseOption,
          name: frontProxySvc.name,
          ...(frontProxySvc.icon && { icon: frontProxySvc.icon }),
          proxies: [
            ...autoSelectGroupNames,
            ...lbBaseGroupNames,
            ...regionLbGroupNames,
            ...baseEligibleNames,
            '直连',
          ],
        },
      ]
    : [];

  const appBuiltinServices = builtinServices.filter((svc) => !baseGroupNameSet.has(svc.name));
  const anchorIndex = appBuiltinServices.findIndex((svc) => svc.name === 'AdBlock');
  const orderedAppServices = sortByGroupOrder(
    appBuiltinServices.toSpliced(
      anchorIndex < 0 ? appBuiltinServices.length : anchorIndex,
      0,
      ...buildCustomServices(reservedNames),
    ),
  );

  const priorityServices = sortRuleServices(orderedAppServices.filter((svc) => svc.priority || svc.reject));
  const cnRouted = orderedAppServices.some((svc) => svc.direct && svc.dns?.length);
  const domainServices = sortRuleServices([
    ...directRules.map((rule) => ({ name: rule, direct: true, rules: [rule], dns: (cnRouted && directDnsPolicies.get(rule)) || [] })),
    ...orderedAppServices.filter((svc) => !svc.priority && !svc.reject),
  ]);
  const ipServices = sortRuleServices([{ name: cnIpRules[0], ipRules: cnIpRules }, ...priorityServices, ...domainServices]);

  priorityRules.push(...priorityServices.flatMap((svc) => svc.rules || []));
  const functionalRules = domainServices.flatMap((svc) => svc.rules || []);
  const functionalIpRules = ipServices.flatMap((svc) => svc.ipRules || []);

  for (const svc of [...priorityServices, ...domainServices]) {
    Object.assign(finalRuleProviders, svc.providers || {});
    if (!svc.reject) dnsPolicies.push(...(svc.dns || []));
  }

  const serviceProxies = [
    '默认代理',
    ...autoSelectGroupNames,
    ...manualGroupNames,
    ...groupNamesOfSelect,
    ...lbBaseGroupNames,
    ...regionLbGroupNames,
    ...(ruleOptionsEnable.分流组添加所有节点 ? allProxiesNames : []),
  ];
  const appServiceGroups = orderedAppServices.map((svc) => {
    const proxies = svc.reject
      ? rejectGroupProxies
      : svc.direct
        ? [...serviceProxies, '直连']
        : serviceProxies;
    const selected = [svc.defaultSelected ?? []].flat().find((name) => proxies.includes(name));
    return {
      ...svc.baseOption,
      name: svc.name,
      ...(svc.icon && { icon: svc.icon }),
      proxies,
      ...(selected !== undefined && { 'default-selected': selected }),
    };
  });

  const orderedGroups = [
    {
      ...selectBaseOption,
      name: '默认代理',
      proxies: [
        ...autoSelectGroupNames,
        ...manualGroupNames,
        ...groupNamesOfSelect,
        ...lbBaseGroupNames,
        ...regionLbGroupNames,
      ],
      icon: `${iconBaseUrl}common/Proxy.svg`,
    },
    ...sortByGroupOrder([
      ...frontProxyGroups,
      ...autoSelectGroups,
      ...manualGroups,
      ...regionSelectGroups,
      ...lbBaseGroups,
      ...regionLoadBalanceGroups,
      ...appServiceGroups,
      createDirectGroup(ruleOptionsEnable.隐藏地区手动选择组),
    ]),
  ];
  return { orderedGroups, functionalRules, functionalIpRules, priorityRules, dnsPolicies, finalRuleProviders };
}

const douyinDNS = ['180.184.1.1#DIRECT', '180.184.2.2#DIRECT'];

const snifferConfig = {
  enable: true,
  'force-dns-mapping': true,
  'parse-pure-ip': true,
  'override-destination': false,
  sniff: {
    HTTP: {
      ports: ['80', '8080-8880'],
    },
    TLS: {
      ports: ['443', '8443'],
    },
    QUIC: {
      ports: ['443', '8443'],
    },
  },
  'skip-domain': [
    'Mijia Cloud',
    '+.push.apple.com',
  ],
  'skip-dst-address': [
    '91.105.192.0/23',
    '91.108.4.0/22',
    '91.108.8.0/21',
    '91.108.16.0/21',
    '91.108.56.0/22',
    '95.161.64.0/20',
    '149.154.160.0/20',
    '185.76.151.0/24',
    '194.221.250.50/32',
    '2001:67c:4e0::/44',
    '2001:b28:f230::/44',
    '2a0a:f280::/29',
    '127.0.0.0/8',
    '10.0.0.0/8',
    '172.16.0.0/12',
    '192.168.0.0/16',
    '100.64.0.0/10',
    '169.254.0.0/16',
    '::1/128',
    'fc00::/7',
    'fe80::/10',
  ],
};

/**
 * 构建 DNS 与 hosts：兼容节点私有 DNS、fake-ip-filter 与订阅 hosts
 */
function buildDnsAndHostsConfig(config, dnsPolicies) {
  const minimalModeEnabled = ruleOptionsEnable.极简国内外分流模式;

  const nodeDns = config['x-node-dns'] || {};
  const proxyServerPolicy = nodeDns['proxy-server-nameserver-policy'] || {};

  const nameserverPolicy = { '*': 'system', 'rule-set:private': 'system', 'rule-set:douyin': undefined };
  for (const [provider, servers] of dnsPolicies) nameserverPolicy[`rule-set:${provider}`] ??= servers;
  nameserverPolicy['rule-set:douyin'] ??= douyinDNS;
  nameserverPolicy[`rule-set:${['cn', ...directDnsRuleProviders].join(',')}`] = chinaDNS;

  const dns = {
    enable: true,
    ipv6: true,
    'cache-algorithm': 'arc',
    'default-nameserver': defaultDNS,
    'enhanced-mode': 'fake-ip',
    'fake-ip-filter': [
      '*',
      'rule-set:cn',
      ...directDnsRuleProviders.map((provider) => `rule-set:${provider}`),
      'rule-set:private',
      'rule-set:fakeip_filter',
      'rule-set:connectcheck',
      ...(minimalModeEnabled ? [] : ruleOptionsEnable.FCM ? ['rule-set:googlefcm'] : []),
      ...(nodeDns['fake-ip-filter'] || []),
    ],
    'fake-ip-range': '198.18.0.1/15',
    'fake-ip-range6': '2001:2::1/48',
    nameserver: policyDNS('默认代理'),
    'nameserver-policy': nameserverPolicy,
    'proxy-server-nameserver': chinaDNS,
    'direct-nameserver': chinaDNS,
    'direct-nameserver-follow-policy': true,
    ...(Object.keys(proxyServerPolicy).length > 0 && {
      'proxy-server-nameserver-policy': proxyServerPolicy,
    }),
  };

  return { dns, hosts: { ...nodeDns.hosts, ...presetHosts } };
}

/**
 * 主入口：覆写订阅配置，生成新的完整 Mihomo 配置
 */
function main(config) {
  const filteredProxies = filterAndNormalizeProxies(config);
  const frontProxyExcluded = getFrontProxyExcludedSet(filteredProxies);
  const generatedRegionData = ruleOptionsEnable.极简国内外分流模式
    ? { regionSelectGroups: [], regionLoadBalanceGroups: [] }
    : buildRegionGroups(filteredProxies, frontProxyExcluded);
  const { orderedGroups, functionalRules, functionalIpRules, priorityRules, dnsPolicies, finalRuleProviders } =
    buildFunctionalGroups(filteredProxies, generatedRegionData, frontProxyExcluded);
  const { dns, hosts } = buildDnsAndHostsConfig(config, dnsPolicies);

  return {
    dns,
    hosts,
    sniffer: snifferConfig,
    profile: {
      'store-selected': true,
      'store-fake-ip': true,
    },
    ntp: {
      enable: true,
      'write-to-system': false,
      server: ntpServer,
      port: 123,
      interval: 360,
    },
    proxies: [...filteredProxies, ...directProxies],
    'proxy-groups': orderedGroups,
    'rule-providers': finalRuleProviders,
    rules: [
      ...prefixRules,
      ...priorityRules,
      ...functionalRules,
      'RULE-SET,geolocation-!cn,默认代理',
      ...functionalIpRules,
      'MATCH,默认代理',
      'NETWORK,UDP,REJECT',
    ],
  };
}