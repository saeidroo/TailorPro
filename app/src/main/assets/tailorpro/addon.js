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

  /* ── ۲) API برای برنامهٔ میزبان (Kotlin → evaluateJavascript) ── */
  window.tpSetModel = k => {
    const i = typeof k === 'number' ? k : MODELS.findIndex(x => x.name === k || x.name.indexOf(k) >= 0);
    if (i < 0) return false; cur = i; pick(); return true;
  };
  window.tpSetMeasurements = o => {
    Object.keys(o || {}).forEach(k => { if (k in M && isFinite(+o[k])) M[k] = +o[k]; });
    fields(); render();
  };
  window.tpListModels = () => JSON.stringify(MODELS.map((x, i) => ({ i, cat: x.cat, name: x.name, fields: x.f })));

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

  /* رفرش رابط پس از افزودن مدل‌ها؛ نام توابع با هستهٔ index.html یکسان است. */
  engines();
  tabs();
  render();
})();
