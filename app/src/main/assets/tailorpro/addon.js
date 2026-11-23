/* TailorPro addon — بعد از اسکریپت اصلی، در یک <script> جدا (قبل از </body>) قرار دهید.
   ۱) رفع خطای دکمه‌های پریست سایز  ۲) API برای اپ اندروید  ۳) مدل‌های جاافتاده  */
(function () {
  /* ── ۱) رفع خطا: در کد اصلی const{size}=p.dataset است ولی دکمه‌ها data-s دارند ── */
  document.addEventListener('click', e => {
    const p = e.target.closest('[data-p]'); if (!p) return;
    const g = SIZE_PRESETS[p.dataset.p], pr = g && g.sizes[p.dataset.s]; if (!pr) return;
    e.stopPropagation();
    Object.keys(pr).forEach(k => { if (M[k] != null) M[k] = pr[k]; });
    fields(); render(); say('پریست ' + p.dataset.s + ' اعمال شد');
  }, true);

  /* API میزبان در index.html تعریف شده؛ این افزونه نباید آن را بازنویسی کند. */

  /* ── ۳) قطعات جدید ── */
  const hood = m => {
    const f = Math.min(1, m.shoulder / 38 + .05),
      P = [[0, 36], [0, 10], ...cub([0, 10], [0, -4], [16, -6], [24, 0], 14), ...cub([24, 0], [34, 4], [36, 20], [34, 36], 14)].map(q => [q[0] * f, q[1] * f]);
    return [{ id: 'hood', name: 'کلاه هود', note: '۲ عدد (چپ و راست) · تقریبی', fold: false, hem: false, pts: P, inner: [],
      grain: [[10 * f, 10 * f], [10 * f, 30 * f]], notches: [],
      dims: [{ a: [0, 36 * f], b: [34 * f, 36 * f], d: -3, c: 'پایین (دور گردن)' }, { a: [0, 0], b: [0, 36 * f], d: -3, c: 'ارتفاع' }] }];
  };
  const lapel = m => {
    const N = NK(m), NL = 2 * (N.lb + N.lf);
    return [
      { id: 'collar-lapel', name: 'یقهٔ برگردان (کت)', note: '۲ عدد روی تا · تقریبی', fold: true,
        pts: [[0, 0], [NL / 2, 0], [NL / 2 + 4, 5.5], [NL / 2 + 1, 8.5], [0, 7.5]], inner: [], grain: [[3, 4], [NL / 2 - 3, 4]], notches: [],
        dims: [{ a: [0, 0], b: [NL / 2, 0], d: 3, c: 'لبهٔ یقه (نصف)', v: NL / 2 }] },
      { id: 'lapel-front', name: 'ریور (برگردان جلو)', note: '۲ عدد (چپ و راست) · تقریبی', fold: false,
        pts: [[0, 0], [6, 0], [13.5, 7.5], [10, 12], [9.5, 26], [0, 26]], inner: [], grain: [[3, 4], [3, 22]], notches: [],
        dims: [{ a: [0, 26], b: [9.5, 26], d: -3, c: 'پهنا' }, { a: [0, 0], b: [0, 26], d: -3, c: 'طول ریور' }] }];
  };
  /* خط پنس روی قطعهٔ جلوی شلوار */
  const pleat = (m, o) => {
    const ps = trs(m, o), E = m.ease + (o.ee || 0), hw = (m.hip + E) / 4, ww = (m.waist + E) / 4 + 1, sx = hw - ww,
      f = ps.find(p => /-front$/.test(p.id));
    f.inner = [...f.inner, [[sx + ww * .45, 0], [sx + ww * .45, 13]]]; return ps;
  };
  const wb = m => rc('wb', 'کمرکش', m.waist + 8, 8, '۱ عدد · روی تا');
  const kang = (w, h) => rc('kang', 'جیب کانگورویی', w, h, '۱ عدد');
  const add = (cat, name, f, fn, p, kid) => { if (!MODELS.some(x => x.name === name)) A(cat, name, f, fn, p || {}, kid); };

  add(WT, 'کت زنانه (یقهٔ برگردان)', TF, m => [...top(m, { L: Lc(m), fl: 3, open: 2.5, id: 'coat', n: 'کت' }, {}), ...lapel(m)], { len: 72, ease: 12 });
  add(WT, 'هودی با کلاه', TF, m => [...top(m, { L: Lc(m), fl: 0, tk: 1, id: 'hoodie2', n: 'هودی' }, { k: 'long' }), ...hood(m), kang(30, 18)], { len: 68, ease: 16 });
  add(WT, 'کاپشن اسپرت', TF, m => [...top(m, { L: Lc(m), fl: 2, open: 2.5, id: 'parka', n: 'کاپشن' }, { k: 'long' }, 'band'), ...hood(m)], { len: 72, ease: 22 });
  add(WT, 'بلوز دکمه‌دار بی‌آستین', TS, m => top(m, { L: Lc(m), sl: 1, open: 1.5, id: 'vblouse', n: 'بلوز' }, null, 'band'), { len: 62 });
  add(SK, 'دامن مینی', FS, m => skt(m, { t: 'aline', fl: 4, n: 'دامن مینی' }), { skirtLen: 40 });
  add(SK, 'دامن مدادی', FS, m => skt(m, { n: 'دامن مدادی', slit: 1 }), { skirtLen: 65 });
  add(SK, 'دامن چین‌دار بلند', FS, m => skt(m, { t: 'pleat', pl: 2.5, n: 'دامن چین‌دار بلند' }), { skirtLen: 90 });
  add(TR, 'شلوار پنس‌دار (فرم‌دار)', FT, m => [...pleat(m, { ee: 6, hm: 21, id: 'pleat', n: 'شلوار پنس‌دار' }), wb(m)]);
  add(TR, 'شلوار بنددار', FT, m => [...trs(m, { ee: 12, rr: 2, hm: 20, id: 'tie', n: 'شلوار بنددار' }), rc('dr', 'بند کمر', m.waist * 1.4, 3, '۱ عدد')]);
  add(OP, 'لباس شب بلند (ماهی)', [...TS, 'skirtLen'], m => dress(m, { sl: 1, nk: 'v', id: 'night', n: 'بالاتنه شب' }, null, { t: 'mermaid', fl: 18, n: 'دامن ماهی' }), { skirtLen: 130 });
  add(OP, 'لباس عروس ساده (پرنسسی)', [...TS, 'skirtLen'], m => dress(m, { sl: 1, nk: 'boat', id: 'bride', n: 'بالاتنه عروس' }, null, { t: 'aline', fl: 28, n: 'دامن عروس' }), { skirtLen: 140, fw: 170 });
  add(MD_, 'شلوار فرم مردانه (پنس‌دار)', FT, m => [...pleat(m, { ee: 6, hm: 22, id: 'mpl', n: 'شلوار فرم' }), wb(m)], MAN);
  add(MD_, 'شلوار جین مردانه', FT, m => [...trs(m, { kn: 2, id: 'mjeans', n: 'شلوار جین مردانه' }), wb(m), rc('pk', 'جیب پشت', 14, 16, '۲ عدد')], MAN);
  add(MD_, 'کاپشن مردانه', TF, m => [...top(m, { L: Lc(m), fl: 3, open: 3, id: 'mparka', n: 'کاپشن' }, { k: 'long' }, 'band'), ...hood(m)], { ...MAN, len: 76, ease: 24 });
  add(MD_, 'هودی مردانه', TF, m => [...top(m, { L: Lc(m), fl: 0, tk: 1, id: 'mhoodie', n: 'هودی' }, { k: 'long' }), ...hood(m), kang(34, 20)], { ...MAN, len: 70, ease: 18 });
  add(MD_, 'کت مردانه (یقهٔ برگردان)', TF, m => [...top(m, { L: Lc(m), fl: 3, open: 3, id: 'mcoat2', n: 'کت' }, {}), ...lapel(m)], { ...MAN, len: 78, ease: 14 });
  add(KD, 'دامن دخترانه', FS, m => skt(m, { t: 'aline', fl: 6, n: 'دامن' }), { ...KID, skirtLen: 32 }, 1);
  add(KD, 'مانتو دخترانه', TF, m => top(m, { L: Lc(m), fl: 4, open: 1.5, id: 'kmanto', n: 'مانتو' }, {}, 'shirt'), { ...KID, len: 62, ease: 12 }, 1);
  add(KD, 'شلوار دخترانه', FT, m => trs(m, { id: 'ktrg', n: 'شلوار دخترانه' }), KID, 1);
  add(KD, 'هودی بچگانه', TF, m => [...top(m, { L: Lc(m), fl: 0, tk: 1, id: 'khoodie', n: 'هودی' }, { k: 'long' }), ...hood(m)], { ...KID, len: 50, ease: 14 }, 1);
  add(KD, 'شلوار بچگانه', FT, m => trs(m, { id: 'childtr', n: 'شلوار بچگانه' }), KID, 1);
  add(KD, 'شلوار نوزادی', FT, m => trs(m, { id: 'babytr2', n: 'شلوار نوزادی' }), BABY, 1);
  add(IR, 'روسری مربع', [], () => [rc('scarf', 'روسری', 100, 100, '۱ عدد · لبه‌ها رولد')]);
  add(IR, 'شال', [], () => [rc('shawl', 'شال', 70, 180, '۱ عدد · لبه‌ها رولد')]);
  add(IR, 'شلوار گشاد محلی (تقریبی)', FT, m => trs(m, { ee: 20, rr: 6, hm: 32, kn: 0, id: 'folktr', n: 'شلوار محلی' }), { hem: 32 });
  add(CP, 'یقهٔ برگردان (کت)', FB, m => lapel(m));
  add(CP, 'کلاه هود', ['shoulder'], m => hood(m));
  add(CP, 'جیب کانگورویی', [], () => [kang(30, 18)]);

  /* ── ۴) تکمیل کاتالوگ زنانه: مدل‌های مستقل با پارامترهای برش مشخص ── */
  // بالاتنه‌ها و بلوزهای زنانه
  add(WT, 'شومیز زنانه', TF, m => top(m, { L: Lc(m), fl: 2, open: 1.5, id: 'w-shomiz', n: 'شومیز' }, { k: 'long' }, 'shirt'), { len: 66, ease: 8 });
  add(WT, 'شومیز آستین‌کوتاه', TF, m => top(m, { L: Lc(m), fl: 2, open: 1.5, id: 'w-shomiz-short', n: 'شومیز' }, { k: 'short' }, 'shirt'), { len: 64, ease: 8 });
  add(WT, 'بلوز یقه هفت', TF, m => top(m, { L: Lc(m), fl: 2, nk: 'v', id: 'w-vneck', n: 'بلوز یقه هفت' }, { k: 'long' }), { len: 62, ease: 8 });
  add(WT, 'بلوز یقه قایقی', TF, m => top(m, { L: Lc(m), fl: 2, nk: 'boat', id: 'w-boat', n: 'بلوز یقه قایقی' }, { k: 'q3' }), { len: 60, ease: 8 });
  add(WT, 'بلوز یقه گرد', TF, m => top(m, { L: Lc(m), fl: 2, nk: 'round', id: 'w-round', n: 'بلوز یقه گرد' }, { k: 'long' }), { len: 62, ease: 8 });
  add(WT, 'کراپ‌تاپ', TS, m => top(m, { L: 28, fl: 1, sl: 1, nk: 'round', id: 'w-crop', n: 'کراپ‌تاپ' }), { len: 45, ease: 4 });
  add(WT, 'تاپ بندی', TS, m => top(m, { L: Lc(m), fl: 1, sl: 1, nk: 'scoop', id: 'w-cami', n: 'تاپ بندی' }), { len: 52, ease: 4 });
  add(WT, 'بلوز فون', TF, m => top(m, { L: Lc(m), fl: 2, id: 'w-flare', n: 'بلوز فون' }, { k: 'bell' }), { len: 64, ease: 10 });
  add(WT, 'بلوز پپلوم', TF, m => top(m, { L: Lc(m), fl: 2, id: 'w-peplum', n: 'بلوز پپلوم' }, { k: 'short' }), { len: 58, ease: 8 });
  // مانتو و لباس بیرونی زنانه
  add(MN, 'مانتو کتی', TF, m => top(m, { L: Lc(m), fl: 3, open: 2.5, id: 'w-blazer-manto', n: 'مانتو کتی' }, {}, 'lapel'), { len: 82, ease: 14 });
  add(MN, 'مانتو جلو باز', TF, m => top(m, { L: Lc(m), fl: 5, open: 5, id: 'w-open-manto', n: 'مانتو جلو باز' }, { k: 'q3' }), { len: 96, ease: 14 });
  add(MN, 'مانتو کمربنددار', TF, m => [...top(m, { L: Lc(m), fl: 5, open: 2, id: 'w-belt-manto', n: 'مانتو کمربنددار' }, { k: 'long' }, 'band'), rc('w-manto-belt', 'کمربند مانتو', m.waist * 1.6, 10, '۱ عدد · کمربند پارچه‌ای')], { len: 100, ease: 12 });
  add(MN, 'بارانی زنانه', TF, m => [...top(m, { L: Lc(m), fl: 6, open: 3, id: 'w-trench', n: 'بارانی' }, { k: 'long' }, 'shirt'), rc('w-trench-belt', 'کمربند بارانی', m.waist * 1.8, 10, '۱ عدد')], { len: 108, ease: 20 });
  add(MN, 'شنل زنانه', ['shoulder', 'len'], m => {
    // الگوی قطاع حلقوی: یک پنل پشت ۱۸۰ درجه و دو پنل جلو ۹۰ درجه؛ ابعاد بر حسب cm.
    const ri = Math.max(5, m.shoulder * .22), ro = ri + m.len;
    const sector = (id, name, start, end, steps) => {
      const arc = (r, reverse) => Array.from({ length: steps + 1 }, (_, i) => {
        const t = start + (end - start) * i / steps;
        return [r * Math.cos(t), r * Math.sin(t)];
      });
      const outer = arc(ro, false), inner = arc(ri, true).reverse();
      return { id, name, note: 'الگوی قطاع شنل · قبل از برش پرو شود', fold: false, hemR: ro,
        pts: [...arc(ri, false), ...outer.reverse()], inner: [], grain: [[(ri + 5) * Math.cos((start + end) / 2), (ri + 5) * Math.sin((start + end) / 2)], [(ro - 5) * Math.cos((start + end) / 2), (ro - 5) * Math.sin((start + end) / 2)]],
        notches: [], dims: [{ a: [ri * Math.cos(start), ri * Math.sin(start)], b: [ro * Math.cos(start), ro * Math.sin(start)], d: 3, c: 'قد شنل', v: m.len }] };
    };
    return [sector('w-cape-back', 'شنل پشت (نیم‌دایره)', -Math.PI / 2, Math.PI / 2, 32),
      sector('w-cape-front-l', 'شنل جلو چپ', Math.PI / 2, Math.PI, 20),
      sector('w-cape-front-r', 'شنل جلو راست', 0, Math.PI / 2, 20)];
  }, { len: 75, ease: 18 });
  // دامن‌های زنانه
  add(SK, 'دامن فون', FS, m => skt(m, { t: 'aline', fl: 12, n: 'دامن فون' }), { skirtLen: 70 });
  add(SK, 'دامن ترک‌دار شش‌ترک', FS, m => skt(m, { t: 'aline', fl: 10, n: 'دامن شش‌ترک (پنل پایه)' }), { skirtLen: 75 });
  add(SK, 'دامن پلیسه', FS, m => skt(m, { t: 'pleat', pl: 2, n: 'دامن پلیسه' }), { skirtLen: 65 });
  add(SK, 'دامن کمرکش', FS, m => [...skt(m, { t: 'pleat', pl: 1.5, n: 'دامن کمرکش' }), wb(m)], { skirtLen: 60 });
  add(SK, 'دامن لنگی', FS, m => [...skt(m, { t: 'aline', fl: 8, n: 'دامن لنگی' }), rc('w-wrap-tie', 'بند دامن لنگی', m.waist * 1.3, 6, '۲ عدد')], { skirtLen: 68 });
  add(SK, 'دامن طبقه‌ای', FS, m => [rc('w-tier-upper', 'طبقه بالایی دامن', m.hip + 12, m.skirtLen * .42, '۱ عدد'), rc('w-tier-lower', 'طبقه پایینی دامن', (m.hip + 12) * 1.7, m.skirtLen * .58, '۱ عدد · چین‌دار')], { skirtLen: 85 });
  // شلوارهای زنانه
  add(TR, 'شلوار پارچه‌ای زنانه', FT, m => [...trs(m, { id: 'w-tailored-trouser', n: 'شلوار پارچه‌ای زنانه', hm: 22, ee: 2 }), rc('w-waistband', 'کمربند شلوار', m.waist + 8, 8, '۱ عدد')]);
  add(TR, 'شلوار دمپا گشاد زنانه', FT, m => trs(m, { id: 'w-wide-leg', n: 'شلوار دمپا گشاد', kn: 0, hm: 34, ee: 8 }), { hem: 34 });
  add(TR, 'شلوار مام‌فیت زنانه', FT, m => [...trs(m, { id: 'w-mom-jeans', n: 'شلوار مام‌فیت', kn: 1, hm: 22, ee: 2, rr: 2 }), rc('w-mom-pocket', 'جیب پشت', 14, 16, '۲ عدد')]);
  add(TR, 'لگ زنانه', FT, m => trs(m, { id: 'w-leggings', n: 'لگ زنانه', ee: -4, hm: 24, kn: 3 }), { hem: 24 });
  add(TR, 'شلوارک زنانه', FT, m => trs(m, { id: 'w-shorts', n: 'شلوارک زنانه', is: 24, hm: 42, kn: 0 }), { inseam: 24, hem: 42 });
  // پیراهن‌ها و لباس‌های یک‌تکه زنانه
  add(OP, 'پیراهن یقه‌دار زنانه', [...TF, 'skirtLen'], m => dress(m, { id: 'w-shirt-dress', n: 'بالاتنه پیراهن یقه‌دار', open: 1.5, fl: 2 }, { k: 'long' }, { t: 'aline', fl: 8, n: 'دامن پیراهن' }), { len: 42, skirtLen: 72, ease: 10 });
  add(OP, 'پیراهن کمردار زنانه', [...TS, 'skirtLen'], m => [...dress(m, { id: 'w-waist-dress', n: 'بالاتنه پیراهن کمردار', sl: 1 }, null, { t: 'aline', fl: 10, n: 'دامن' }), rc('w-dress-belt', 'کمربند پیراهن', m.waist * 1.5, 8, '۱ عدد')], { len: 42, skirtLen: 75, ease: 8 });
  add(OP, 'پیراهن عروسکی', [...TS, 'skirtLen'], m => dress(m, { id: 'w-babydoll', n: 'بالاتنه عروسکی', sl: 1, nk: 'round' }, null, { t: 'pleat', pl: 2.2, n: 'دامن چین‌دار عروسکی' }), { len: 42, skirtLen: 55, ease: 12 });
  add(OP, 'پیراهن ماکسی', [...TS, 'skirtLen'], m => dress(m, { id: 'w-maxi', n: 'بالاتنه ماکسی', sl: 1, nk: 'v' }, null, { t: 'aline', fl: 14, n: 'دامن ماکسی' }), { len: 42, skirtLen: 125, ease: 10 });
  add(OP, 'پیراهن یقه دلبری', [...TS, 'skirtLen'], m => dress(m, { id: 'w-sweetheart', n: 'بالاتنه یقه دلبری', sl: 1, nk: 'scoop' }, null, { t: 'aline', fl: 16, n: 'دامن' }), { len: 42, skirtLen: 95, ease: 8 });
  add(OP, 'سرهمی زنانه', [...TF, 'skirtLen'], m => [...top(m, { L: 0, id: 'w-jumpsuit-top', n: 'بالاتنه سرهمی' }, { k: 'short' }), ...trs(m, { id: 'w-jumpsuit-pants', n: 'پایین‌تنه سرهمی', ee: 8, rr: 2 })], { len: 42, skirtLen: 78, ease: 14 });
  add(OP, 'اورال شورت زنانه', [...TF, 'skirtLen'], m => [...top(m, { L: 0, id: 'w-romper-top', n: 'بالاتنه اورال' }, { k: 'short' }), ...trs(m, { id: 'w-romper-short', n: 'شورت اورال', is: 20, hm: 40, kn: 0 })], { len: 42, skirtLen: 24, ease: 12 });

  /* رفرش رابط پس از افزودن مدل‌ها؛ نام توابع با هستهٔ index.html یکسان است. */
  engines();
  tabs();
  render();
})();
