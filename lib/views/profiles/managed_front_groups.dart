import 'package:bett_box/models/models.dart';

Set<String> extractFrontGroups(Map<String, dynamic> data) {
  final raw = data['frontGroups'];
  if (raw is! List) return const {};

  return {
    for (final item in raw)
      if (item is String && item.isNotEmpty) item,
  };
}

List<String> runtimeFrontGroups(Iterable<Group> groups) {
  return [for (final group in groups) group.name];
}
