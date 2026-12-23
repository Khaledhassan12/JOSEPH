def add_after(path, anchor_key, lines):
    t = open(path, encoding='utf-8').read()
    out = []
    done = False
    for line in t.split('\n'):
        if anchor_key in line:
            out.append(line)
            out.extend(lines)
            done = True
        else:
            out.append(line)
    assert done, (path, anchor_key)
    open(path, 'w', encoding='utf-8').write('\n'.join(out))


en = 'app/src/main/res/values/strings.xml'
ar = 'app/src/main/res/values-ar/strings.xml'
E = [
('settingsfile_section_row', '%1$s: %2$s'),
('settingsfile_on', 'On'),
('settingsfile_light_or_dark', 'Light or dark'),
('settingsfile_numbers_not_in_your_contacts', 'Numbers not in your contacts'),
('settingsfile_at_once', 'At once'),
('settingsfile_to_the_trash', 'here go to Recently deleted for %1$s days. Kept ones stay'),
('settingsfile_older_ones', 'Older ones %1$s'),
('settingsfile_shorter_ones', 'Shorter ones %1$s'),
('settingsfile_machine_goes_off', 'The answering machine goes off with it'),
('settingsfile_messenger_needs_android_14', 'Messenger calls: recording them needs Android 14 or later'),
('settingsfile_no_earpiece', 'Play recordings: this phone has no earpiece'),
('settingsfile_no_honor_app', "File names: this phone has no Honor\\'s Phone app"),
]
A = [
('settingsfile_section_row', '%1$s: %2$s'),
('settingsfile_on', 'شغال'),
('settingsfile_light_or_dark', 'فاتح ولا غامق'),
('settingsfile_numbers_not_in_your_contacts', 'أرقام مش من جهات الاتصال بتاعتك'),
('settingsfile_at_once', 'على طول'),
('settingsfile_to_the_trash', 'هنا بيروحوا لـ«المحذوف قريب» لمدة %1$s يوم. اللي متحفظ بيفضل'),
('settingsfile_older_ones', 'الأقدم %1$s'),
('settingsfile_shorter_ones', 'الأقصر %1$s'),
('settingsfile_machine_goes_off', 'الرد الآلي بيقفل معاه'),
('settingsfile_messenger_needs_android_14', 'مكالمات الماسنجر: تسجيلها محتاج أندرويد 14 أو أحدث'),
('settingsfile_no_earpiece', 'تشغيل التسجيلات: الموبايل ده مفيش فيه سماعة أذن'),
('settingsfile_no_honor_app', 'أسماء الملفات: الموبايل ده مفيش فيه تطبيق Phone بتاع Honor'),
]

add_after(en, '<string name="settingsplan_mono_if_only_your_voice">', ['    <string name="%s">%s</string>' % (k, v) for k, v in E])
add_after(ar, '<string name="settingsplan_mono_if_only_your_voice">', ['    <string name="%s">%s</string>' % (k, v) for k, v in A])
print('added', len(E), len(A))
