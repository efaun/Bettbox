import 'package:bett_box/enum/enum.dart';
import 'package:bett_box/models/models.dart';
import 'package:bett_box/views/profiles/managed_front_groups.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('extracts only non-empty string front groups', () {
    expect(
      extractFrontGroups({
        'frontGroups': ['选择组', 42, '', null, '测速组'],
      }),
      {'选择组', '测速组'},
    );
  });

  test('invalid front group payloads degrade to an empty set', () {
    expect(extractFrontGroups({}), isEmpty);
    expect(extractFrontGroups({'frontGroups': '选择组'}), isEmpty);
  });

  test('returns names for every runtime group type', () {
    expect(
      runtimeFrontGroups([
        const Group(name: '选择组', type: GroupType.Selector),
        const Group(name: '测速组', type: GroupType.URLTest),
        const Group(name: '回退组', type: GroupType.Fallback),
        const Group(name: '负载组', type: GroupType.LoadBalance),
      ]),
      ['选择组', '测速组', '回退组', '负载组'],
    );
  });
}
