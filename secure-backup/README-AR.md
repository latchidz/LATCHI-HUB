# النسخة المشفّرة للاعتمادات والتوقيع

أذن المالك صراحةً بحفظ التوكنات ومفاتيح التوقيع، ثم وافق على تخزينها داخل خزنة مشفّرة وتسليمه مفتاحها خارج المستودع. لا توجد أسرار واضحة أو مفتاح فك هنا.

- `credentials-v1.latchivault`: AES-256-GCM؛ مفتاح عشوائي256بت وnonceعشوائي96بت، ووسم تحقق أصالة128بت، مع مصادقة الرأس كـAAD.
- vault id: `2e8fe6c4-bb75-4c39-ad7b-b7fa34cd208e`. SHA-256للملف المشفر: `834b6b718624b42e51017fc1d1b59b77a6755acb1dbbfe646370e9f29a57f194`.
- النطاق: مخزن الاعتمادات المحلي المسجل ومفاتيح التوقيع المتاحة، محفوظة كاملة داخل التشفير؛4سجلات اعتماد ومفتاحا توقيع. لا مذكرات عمل أو صور مرجعية خاصة هنا.
- `restore.py` أداة استرجاع محلية بلا شبكة؛ لا تنفذ الملفات المسترجعة، وترفض الكتابة داخل مستودعGitأو طمس مجلد غير فارغ. لكل ملف تحقق SHA-256، والمخرجات0700/0600.

## الاسترجاع
احصل على **ملف المفتاح المنفصل الذي تسلّمه المالك** من مكان آمن خارج GitHub. لا تُضف ملف المفتاح أو حزمةrecovery-kitإلى هذا المستودع أو أي فرع/Issue/Release.

```sh
python3 -m pip install -r secure-backup/requirements.txt
python3 secure-backup/restore.py --vault secure-backup/credentials-v1.latchivault --key-file /safe/outside-git/LATCHI-HUB-recovery-key.json --verify-only
python3 secure-backup/restore.py --vault secure-backup/credentials-v1.latchivault --key-file /safe/outside-git/LATCHI-HUB-recovery-key.json --output /safe/outside-git/restored-latchi-secrets
```

راجعBACKUP-MANIFEST.jsonالمسترجع لخريطة المسارات؛ الاسترجاع لا يكتب تلقائيًا إلى ملفات الاعتماد التشغيلية الأصلية. علىWindowsاستخدمpythonومساراتك الفعلية خارج مجلدGit. التعليمات أمثلة وليست مسارات موجودة لديك.

**المفتاح المنفصل لازم للاسترجاع؛ فقدانه قد يجعل النسخة غير قابلة للفك.** خصوصية المستودع ليست بديلًا عن التشفير. من يملك ملف الخزنة والمفتاح معًا يستطيع قراءة الأسرار. لا سجل Git أو تطبيق Android يملك المفتاح هنا.
