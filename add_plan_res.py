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
('settingsplan_one_setting_not_usable', '1 setting in the file is not one this version of Joseph can use'),
('settingsplan_settings_not_usable', '%1$s settings in the file are not ones this version of Joseph can use'),
('settingsplan_rules_held', 'Whose calls to keep stays as it was here: %1$s'),
('settingsplan_file_has_nobody', 'the file has nobody Joseph can look for'),
('settingsplan_contacts_unread_one', 'Joseph could not read the contacts when it made the file, so the person chosen then is not in it'),
('settingsplan_contacts_unread_many', 'Joseph could not read the contacts when it made the file, so the %1$s people chosen then are not in it'),
('settingsplan_allow_contacts_and_import', 'Joseph could not read your contacts. Allow them and import the file again'),
('settingsplan_contacts_did_not_answer', 'your contacts did not answer. Import the file again'),
('settingsplan_person_not_in_contacts', 'the person in the file is not in your contacts'),
('settingsplan_none_in_contacts', 'none of the people in the file are in your contacts'),
('settingsplan_stranger_machine_answers', "Not in this phone\\'s contacts, so the answering machine answers this number"),
('settingsplan_stranger_machine_does_not', "Not in this phone\\'s contacts, so the answering machine does not answer this number"),
('settingsplan_stranger_kept', "Not in this phone\\'s contacts, so calls with this number are kept"),
('settingsplan_stranger_not_kept', "Not in this phone\\'s contacts, so calls with this number are not kept"),
('settingsplan_chosen_here_not_in_file', 'Chosen on this phone, not in the file: taken off the list'),
('settingsplan_and_one_more_number', ' and 1 more number'),
('settingsplan_and_more_numbers', ' and %1$s more numbers'),
('settingsplan_also_has_numbers', 'The file also has %1$s for this person, not in this contact'),
('settingsplan_nobody', 'Nobody'),
('settingsplan_not_the_same_ones', '%1$s, not the same ones'),
('settingsplan_decides_only_whom', 'Decides only whom the answering machine answers, while Joseph asks about each call'),
('settingsplan_and_more', ' and %1$s more'),
('settingsplan_what_waits_needs_them', '%1$s needs them'),
('settingsplan_what_waits_need_them', '%1$s need them'),
('settingsplan_choose_honor_folder', 'Choose %1$s'),
('settingsplan_honor_folder_only', "Honor\\'s Phone app plays recordings from this folder only"),
('settingsplan_choose_folder', 'Choose your recordings folder'),
('settingsplan_until_then_standard_folder', 'Until then, they go to the standard Recordings folder'),
('settingsplan_choose_people', 'Choose the people in Whose calls to keep'),
('settingsplan_until_then_unchanged', 'Until then, it stays as it was on this phone'),
('settingsplan_add_one_person', 'Add 1 person missing from your contacts'),
('settingsplan_add_people', 'Add %1$s people missing from your contacts'),
('settingsplan_then_choose_them', '%1$s. Then choose them in Whose calls to keep'),
('settingsplan_turn_on_machine', 'Turn on the answering machine'),
('settingsplan_record_greeting_or_file', 'Record a greeting first, or use an audio file'),
('settingsplan_greeting_here', 'Your greeting is here already'),
('settingsplan_turn_on_record_button', 'Turn on Record button over calls'),
('settingsplan_android_must_allow', 'Android has to allow it on each phone'),
('settingsplan_turn_on_caller_names', 'Turn on Show who called'),
('settingsplan_for_messenger_calls_allow', 'For messenger calls. Android has to allow it on each phone'),
('settingsplan_turn_on_start_without_wifi', 'Turn on Start without Wi-Fi'),
('settingsplan_port_open_to_any_network', 'It opens a debugging port to any network, so a file never turns it on'),
('settingsplan_mono_if_needed', 'Phone calls in mono, if you need it'),
('settingsplan_mono_if_only_your_voice', 'Turn it on if phone calls have only your voice here too'),
]
A = [
('settingsplan_one_setting_not_usable', 'إعداد واحد في الملف مش من الإعدادات اللي النسخة دي من Joseph تعرفها'),
('settingsplan_settings_not_usable', '%1$s إعدادات في الملف مش من اللي النسخة دي من Joseph تعرفها'),
('settingsplan_rules_held', '«مكالمات مين تتحفظ» هتفضل زي ما هي هنا: %1$s'),
('settingsplan_file_has_nobody', 'الملف مفيش فيه حد Joseph يقدر يدوّر عليه'),
('settingsplan_contacts_unread_one', 'Joseph ماعرفش يقرا جهات الاتصال وقت ما عمل الملف، فالشخص اللي كان متختار ساعتها مش موجود فيه'),
('settingsplan_contacts_unread_many', 'Joseph ماعرفش يقرا جهات الاتصال وقت ما عمل الملف، فـ %1$s شخص اللي كانوا متختارين ساعتها مش موجودين فيه'),
('settingsplan_allow_contacts_and_import', 'Joseph ماعرفش يقرا جهات الاتصال بتاعتك. اسمح بيها واستورد الملف تاني'),
('settingsplan_contacts_did_not_answer', 'جهات الاتصال مارضيتش تجاوب. استورد الملف تاني'),
('settingsplan_person_not_in_contacts', 'الشخص اللي في الملف مش في جهات الاتصال بتاعتك'),
('settingsplan_none_in_contacts', 'مفيش حد من الناس اللي في الملف موجود في جهات الاتصال بتاعتك'),
('settingsplan_stranger_machine_answers', 'مش من جهات الاتصال على الموبايل ده، فالرد الآلي بيرد على الرقم ده'),
('settingsplan_stranger_machine_does_not', 'مش من جهات الاتصال على الموبايل ده، فالرد الآلي مش بيرد على الرقم ده'),
('settingsplan_stranger_kept', 'مش من جهات الاتصال على الموبايل ده، فالمكالمات من الرقم ده بتتحفظ'),
('settingsplan_stranger_not_kept', 'مش من جهات الاتصال على الموبايل ده، فالمكالمات من الرقم ده مش بتتحفظ'),
('settingsplan_chosen_here_not_in_file', 'متختار على الموبايل ده، ومش في الملف: اتشال من القايمة'),
('settingsplan_and_one_more_number', ' ورقم واحد كمان'),
('settingsplan_and_more_numbers', ' و%1$s أرقام كمان'),
('settingsplan_also_has_numbers', 'الملف فيه كمان %1$s للشخص ده، ومش في جهة الاتصال دي'),
('settingsplan_nobody', 'مفيش حد'),
('settingsplan_not_the_same_ones', '%1$s، بس مش نفس الناس'),
('settingsplan_decides_only_whom', 'بيحدد بس الرد الآلي بيرد على مين، وJoseph بيسأل عن كل مكالمة'),
('settingsplan_and_more', ' و%1$s كمان'),
('settingsplan_what_waits_needs_them', '%1$s محتاجينها'),
('settingsplan_what_waits_need_them', '%1$s محتاجينها'),
('settingsplan_choose_honor_folder', 'اختار %1$s'),
('settingsplan_honor_folder_only', 'تطبيق Phone بتاع Honor بيشغّل التسجيلات من الفولدر ده بس'),
('settingsplan_choose_folder', 'اختار فولدر التسجيلات بتاعك'),
('settingsplan_until_then_standard_folder', 'لحد وقتها، بيروحوا لفولدر Recordings الافتراضي'),
('settingsplan_choose_people', 'اختار الناس في «مكالمات مين تتحفظ»'),
('settingsplan_until_then_unchanged', 'لحد وقتها، هيفضل زي ما هو على الموبايل ده'),
('settingsplan_add_one_person', 'ضيف شخص واحد ناقص من جهات الاتصال'),
('settingsplan_add_people', 'ضيف %1$s شخص ناقصين من جهات الاتصال'),
('settingsplan_then_choose_them', '%1$s. وبعدين اختارهم في «مكالمات مين تتحفظ»'),
('settingsplan_turn_on_machine', 'شغّل الرد الآلي'),
('settingsplan_record_greeting_or_file', 'سجّل ترحيب الأول، أو استخدم ملف صوتي'),
('settingsplan_greeting_here', 'الترحيب بتاعك موجود هنا خلاص'),
('settingsplan_turn_on_record_button', 'شغّل زرار التسجيل فوق المكالمات'),
('settingsplan_android_must_allow', 'أندرويد لازم يسمح بيه على كل موبايل'),
('settingsplan_turn_on_caller_names', 'شغّل «بيّن مين اتصل»'),
('settingsplan_for_messenger_calls_allow', 'لمكالمات الماسنجر. وأندرويد لازم يسمح بيه على كل موبايل'),
('settingsplan_turn_on_start_without_wifi', 'شغّل «يشتغل من غير واي فاي»'),
('settingsplan_port_open_to_any_network', 'بيفتح بورت تصحيح على أي شبكة، فملف مش بيشغّله'),
('settingsplan_mono_if_needed', 'مكالمات التليفون مونو، لو محتاجها'),
('settingsplan_mono_if_only_your_voice', 'شغّلها لو مكالمات التليفون فيها صوتك بس هنا كمان'),
]

add_after(en, '<string name="settingsfile_left_to_do_here">', ['    <string name="%s">%s</string>' % (k, v) for k, v in E])
add_after(ar, '<string name="settingsfile_left_to_do_here">', ['    <string name="%s">%s</string>' % (k, v) for k, v in A])
print('added', len(E), len(A))
