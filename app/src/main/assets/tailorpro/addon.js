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

  /* ── ۵) سری دوم مدل‌های زنانه؛ هر نام به تابع تولید قطعه مستقل متصل است ── */
  const womanSkirt = (m, type, name, opts={}) => {
    const pieces = skt(m, { t:type, n:name, ...opts });
    return pieces;
  };
  const womanPants = (m, id, name, opts={}) => trs(m, { id, n:name, ...opts });
  const womanTop = (m, id, name, opts={}, sleeve={k:'long'}, collar='shirt') =>
    top(m, { L:Lc(m), id, n:name, fl:opts.fl??2, open:opts.open??1.5,
      nk:opts.nk||'round', tk:opts.tk, sl:opts.sl }, sleeve, collar);

  // مدل‌های تکمیلی بالاتنه و مانتو
  add(WT, 'بلوز رگلان زنانه', TF, m => womanTop(m,'w-raglan','بلوز رگلان',{fl:1}, {k:'long'}, 'band'), {len:62,ease:8});
  add(WT, 'بلوز یقه اسکی', TF, m => [...womanTop(m,'w-turtle','بلوز یقه اسکی',{fl:2,nk:'round'},{k:'long'},null),rc('w-turtle-neck','یقه اسکی',m.bust/5+8,9,'۱ عدد · دولا')], {len:62,ease:10});
  add(WT, 'بلوز آف‌شولدر', TS, m => womanTop(m,'w-offshoulder','بلوز آف‌شولدر',{fl:2,nk:'boat',sl:1},null,null), {len:48,ease:8});
  add(WT, 'بلوز wrap (لنگی)', TF, m => [...womanTop(m,'w-wrap','بلوز لنگی',{fl:3,open:8,nk:'v'},{k:'long'},null),rc('w-wrap-tie-a','بند جلو',m.waist*1.25,5,'۱ عدد'),rc('w-wrap-tie-b','بند داخل',m.waist,5,'۱ عدد')], {len:60,ease:8});
  add(WT, 'بلوز یقه چین‌دار', TF, m => [...womanTop(m,'w-ruffle','بلوز یقه چین‌دار',{fl:2},{k:'long'},'band'),rc('w-ruffle-strip','نوار چین یقه',m.bust*.45,7,'۱ عدد · چین‌دار')], {len:60,ease:8});
  add(MN, 'کت بلیزر زنانه', TF, m => womanTop(m,'w-blazer','کت بلیزر',{fl:3,open:3},{k:'long'},'lapel'), {len:68,ease:14});
  add(MN, 'مانتو عبایی', TF, m => [...womanTop(m,'w-abaya','مانتو عبایی',{fl:18,open:2},{k:'q3'},'band'),rc('w-abaya-belt','بند مانتو عبایی',m.waist*1.6,6,'۱ عدد')], {len:118,ease:28});
  add(MN, 'مانتو کلوش', TF, m => womanTop(m,'w-flare-manto','مانتو کلوش',{fl:20,open:2},{k:'long'},'shirt'), {len:105,ease:18});
  add(MN, 'پالتو کمربنددار زنانه', TF, m => [...womanTop(m,'w-belt-coat','پالتو کمربنددار',{fl:8,open:3},{k:'long'},'shirt'),rc('w-coat-belt','کمربند پالتو',m.waist*1.8,9,'۱ عدد')], {len:110,ease:24});
  // دامن‌های تکمیلی
  add(SK, 'دامن ترک‌دار هشت‌ترک', FS, m => womanSkirt(m,'aline','دامن هشت‌ترک',{fl:14}), {skirtLen:78});
  add(SK, 'دامن ترک‌دار دوازده‌ترک', FS, m => womanSkirt(m,'aline','دامن دوازده‌ترک',{fl:18}), {skirtLen:82});
  add(SK, 'دامن کلوش دوطبقه', FS, m => [...womanSkirt(m,'circle','طبقه بالایی دامن کلوش'),rc('w-double-circle-tier','طبقه دوم کلوش',m.hip*2.1,m.skirtLen*.55,'۱ عدد · چین‌دار')], {skirtLen:72,fw:170});
  add(SK, 'دامن فون با پیلی', FS, m => [...womanSkirt(m,'aline','دامن فون پیلی‌دار',{fl:10}),rc('w-pleat-facing','لایه پیلی',m.waist*.5,12,'۲ عدد')], {skirtLen:68});
  add(SK, 'دامن لاله‌ای', FS, m => womanSkirt(m,'aline','دامن لاله‌ای',{fl:5}), {skirtLen:58});
  add(SK, 'دامن ماهی دنباله‌دار', FS, m => womanSkirt(m,'mermaid','دامن ماهی دنباله‌دار',{fl:28}), {skirtLen:112});
  add(SK, 'دامن شلواری زنانه', FT, m => womanPants(m,'w-culotte','دامن شلواری',{hm:58,kn:0,ee:12,rr:0}), {hem:58});
  // شلوارهای تکمیلی
  add(TR, 'شلوار پالازو زنانه', FT, m => womanPants(m,'w-palazzo','شلوار پالازو',{hm:62,kn:0,ee:10}), {hem:62});
  add(TR, 'شلوار اسلش زنانه', FT, m => [...womanPants(m,'w-jogger','شلوار اسلش',{hm:28,kn:3,ee:8}),rc('w-jogger-cuff','مچ شلوار اسلش',m.hem+4,8,'۲ عدد')], {hem:28});
  add(TR, 'شلوار دمپا بوت‌کات زنانه', FT, m => womanPants(m,'w-bootcut','شلوار بوت‌کات',{hm:42,kn:2,ee:2}), {hem:42});
  add(TR, 'شلوار فاق‌بلند زنانه', FT, m => womanPants(m,'w-highrise','شلوار فاق‌بلند',{rr:4,hm:24,kn:2}), {rise:31});
  add(TR, 'شلوارک برمودا زنانه', FT, m => womanPants(m,'w-bermuda','شلوارک برمودا',{is:32,hm:48,kn:0}), {inseam:32,hem:48});
  // لباس‌های یک‌تکه و مجلسی
  add(OP, 'پیراهن دکلته زنانه', [...TS,'skirtLen'], m => [...dress(m,{id:'w-bandeau',n:'بالاتنه دکلته',sl:1,nk:'scoop'},null,{t:'aline',fl:18,n:'دامن دکلته'}),rc('w-bandeau-facing','لایی و سجاف دکلته',m.bust*.65,7,'۲ عدد')], {len:40,skirtLen:105,ease:6});
  add(OP, 'پیراهن عروس برش‌دار', [...TS,'skirtLen'], m => dress(m,{id:'w-bridal-seam',n:'بالاتنه عروس برش‌دار',sl:1,nk:'heart'},null,{t:'aline',fl:24,n:'دامن عروس'}), {len:42,skirtLen:138,ease:10});
  add(OP, 'پیراهن یقه قایقی', [...TS,'skirtLen'], m => dress(m,{id:'w-boat-dress',n:'بالاتنه یقه قایقی',sl:1,nk:'boat'},null,{t:'aline',fl:10,n:'دامن پیراهن'}), {len:42,skirtLen:82,ease:8});
  add(OP, 'پیراهن آستین‌دار کلوش', [...TF,'skirtLen'], m => dress(m,{id:'w-sleeve-flare',n:'بالاتنه پیراهن کلوش'}, {k:'q3'}, {t:'circle',n:'دامن کلوش'}), {len:42,skirtLen:82,ease:10,fw:170});
  add(OP, 'پیراهن ساحلی زنانه', [...TS,'skirtLen'], m => dress(m,{id:'w-beach',n:'بالاتنه ساحلی',sl:1,nk:'scoop'},null,{t:'pleat',pl:2.4,n:'دامن چین‌دار ساحلی'}), {len:42,skirtLen:92,ease:18});
  add(OP, 'پیراهن بارداری چین‌دار', [...TS,'skirtLen'], m => dress(m,{id:'w-maternity-gather',n:'بالاتنه بارداری',sl:1},{k:'short'},{t:'pleat',pl:2.2,n:'دامن چین‌دار'}), {len:48,skirtLen:90,ease:24});
  add(OP, 'تونیک بلند زنانه', TF, m => womanTop(m,'w-long-tunic','تونیک بلند',{fl:8,tk:2},{k:'q3'},'band'), {len:104,ease:14});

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
  const sixGoreSkirt = m => {
    const L=m.skirtLen, H=20, w=(m.waist+m.ease)/6, h=(m.hip+m.ease)/6, hem=h+Math.max(5,L*.12);
    const right=[...cub([w/2,0],[w/2+(h-w)*.16,5],[h/2-(h-w)*.08,15],[h/2,H],12),
      ...cub([h/2,H],[h/2+(hem-h)*.2,H+(L-H)*.45],[hem/2-(hem-h)*.1,L-5],[hem/2,L],16).slice(1)];
    const left=right.map(([x,y])=>[-x,y]).reverse();
    const outline=[[ -w/2,0],[w/2,0],...right.slice(1),...left.slice(0,-1)];
    return Array.from({length:6},(_,i)=>({
      id:'w-six-gore-'+(i+1),name:'دامن شش‌ترک · پنل '+(i+1),
      note:'۶ پنل هم‌شکل؛ هر پنل یک بار برش شود؛ مجموعاً ۶ پنل',
      fold:false,pts:outline.map(([x,y])=>[x+w/2+2,y]),inner:[],
      grain:[[w/2+2,7],[w/2+2,L-7]],notches:[[w/2+2,H]],
      dims:[
        {a:[2,0],b:[w+2,0],d:3,c:'یک‌ششم دور کمر',v:w},
        {a:[2,H],b:[h+2,H],d:3,c:'یک‌ششم دور باسن',v:h},
        {a:[2,L],b:[hem+2,L],d:-3,c:'یک‌ششم لبه پایین',v:hem},
        {a:[w+2,0],b:[hem+2,L],d:3,c:'قد دامن',v:L}
      ]
    }));
  };
  add(SK, 'دامن ترک‌دار شش‌ترک', FS, m => sixGoreSkirt(m), { skirtLen: 75 });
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
  add(OP, 'سرهمی زنانه', [...FB, ...SL, ...FT], m => [...top(m, { L: 0, id: 'w-jumpsuit-top', n: 'بالاتنه سرهمی' }, { k: 'short' }), ...trs(m, { id: 'w-jumpsuit-pants', n: 'پایین‌تنه سرهمی', ee: 8, rr: 2 })], { len: 42, skirtLen: 78, ease: 14 });
  add(OP, 'اورال شورت زنانه', [...FB, ...SL, ...FT], m => [...top(m, { L: 0, id: 'w-romper-top', n: 'بالاتنه اورال' }, { k: 'short' }), ...trs(m, { id: 'w-romper-short', n: 'شورت اورال', is: 20, hm: 40, kn: 0 })], { len: 42, skirtLen: 24, ease: 12 });

  /* اکسسوری‌های اختصاصی؛ همه ابعاد بر حسب سانتی‌متر هستند. */
  Object.assign(M, {head:48, hand:14, neck:26});
  Object.assign(DEF, {head:48, hand:14, neck:26});
  Object.assign(LBL, {head:'دور سر', hand:'دور کف دست', neck:'دور گردن'});

  add(CP, 'کلاه نوزاد', ['head'], m => {
    const r=m.head/6.283185307, h=Math.max(12,r*1.05);
    const pts=[[0,0],...cub([0,0],[r*.25,-h*.18],[r*.75,-h*.18],[r,-h*.02],16),
      ...cub([r,-h*.02],[r*1.05,h*.5],[r*.55,h],[0,h],16),
      ...cub([0,h],[-r*.55,h],[-r*1.05,h*.5],[-r,-h*.02],16),
      ...cub([-r,-h*.02],[-r*.75,-h*.18],[-r*.25,-h*.18],[0,0],16)];
    return [{id:'baby-hat-crown',name:'تاج کلاه نوزاد',note:'۲ پنل هم‌شکل؛ درز تاج کنترل شود',fold:false,pts,inner:[],grain:[[0,4],[0,h-4]],notches:[],dims:[{a:[-r,0],b:[r,0],d:3,c:'عرض تاج'}]},
      rc('baby-hat-band','نوار دور کلاه',m.head+2,5,'۱ عدد')];
  }, {head:48});

  add(CP, 'دستکش نوزاد', ['hand','wrist'], m => {
    const w=Math.max(m.hand*.62,m.wrist*.9), h=Math.max(9,m.hand*.78);
    const pts=[[0,0],...cub([0,0],[-w*.1,-h*.25],[-w*.65,-h*.5],[-w*.55,-h*.85],12),
      ...cub([-w*.55,-h*.85],[-w*.35,-h*1.08],[-w*.12,-h*.88],[0,-h*.62],10),
      ...cub([0,-h*.62],[w*.12,-h*.88],[w*.35,-h*1.08],[w*.55,-h*.85],10),
      ...cub([w*.55,-h*.85],[w*.65,-h*.5],[w*.1,-h*.25],[0,0],12)];
    return [{id:'baby-mitten',name:'دستکش نوزاد',note:'۲ لایه برای هر دست؛ کف دست و مچ ملاک است',fold:false,pts,inner:[],grain:[[0,-2],[0,-h*.55]],notches:[],dims:[
      {a:[-w*.55,-h*.4],b:[w*.55,-h*.4],d:3,c:'عرض کف دست',v:m.hand},
      {a:[-w*.35,0],b:[w*.35,0],d:-3,c:'دهانه مچ',v:m.wrist}] }];
  }, {hand:14,wrist:11});

  add(CP, 'پیش‌بند', ['neck','len'], m => {
    const w=Math.max(18,m.neck*.72), h=m.len;
    const pts=[[-w*.32,0],...cub([-w*.32,0],[-w*.2,3],[-w*.5,8],[-w*.5,13],12),
      [-w*.5,h*.72],...cub([-w*.5,h*.72],[-w*.52,h*.94],[0,h],[0,h],12),
      ...cub([0,h],[w*.52,h*.94],[w*.5,h*.72],[w*.5,h*.72],12),[w*.5,13],
      ...cub([w*.5,13],[w*.5,8],[w*.2,3],[w*.32,0],12)];
    return [{id:'bib-body',name:'پیش‌بند کودک',note:'۱ عدد؛ بند گردن جداگانه',fold:false,pts,inner:[],grain:[[0,5],[0,h-5]],notches:[],dims:[
      {a:[-w*.5,h*.72],b:[w*.5,h*.72],d:3,c:'عرض پایین'},
      {a:[0,0],b:[0,h],d:-3,c:'قد پیش‌بند',v:h}]},
      rc('bib-neck-strap','بند گردن پیش‌بند',m.neck+12,3,'۱ عدد')];
  }, {neck:26,len:24});

  add(CP, 'شنل عروس', ['shoulder','len'], m => {
    const ri=Math.max(8,m.shoulder*.24), ro=ri+m.len;
    const sector=(id,name,start,end)=>{
      const pts=[];
      for(let j=0;j<=36;j++){const t=start+(end-start)*j/36;pts.push([ro*Math.cos(t),ro*Math.sin(t)]);}
      for(let j=36;j>=0;j--){const t=start+(end-start)*j/36;pts.push([ri*Math.cos(t),ri*Math.sin(t)]);}
      return {id,name,note:'قطاع منحنی؛ پیش از برش پرو شود',fold:false,pts,inner:[],grain:[[ri+4,0],[ro-4,0]],notches:[],dims:[{a:[ri,0],b:[ro,0],d:3,c:'قد شنل',v:m.len}]};
    };
    return [sector('bridal-cape-back','شنل پشت',Math.PI,2*Math.PI),
      sector('bridal-cape-left','شنل جلو چپ',Math.PI/2,Math.PI),
      sector('bridal-cape-right','شنل جلو راست',0,Math.PI/2)];
  }, {shoulder:38,len:90});

  add(CP, 'تور عروس', ['len'], m => {
    const w=Math.max(70,m.len*.9), h=m.len;
    const pts=[[-w/2,0],...cub([-w/2,0],[-w*.52,h*.3],[-w*.35,h*.85],[0,h],20),
      ...cub([0,h],[w*.35,h*.85],[w*.52,h*.3],[w/2,0],20)];
    return [{id:'bridal-veil',name:'تور عروس',note:'۱ لایه؛ لبه پایین منحنی',fold:true,pts,inner:[],grain:[[0,5],[0,h-5]],notches:[],dims:[
      {a:[-w/2,0],b:[w/2,0],d:3,c:'عرض اتصال'},
      {a:[0,0],b:[0,h],d:-3,c:'قد تور',v:h}]}];
  }, {len:120});

  /* نام‌های رسمی پروفایل‌های Kotlin باید دقیقاً در بانک MODELS موجود باشند. */
  add(SK, 'دامن راسته', FS, m => skt(m,{t:'straight',n:'دامن راسته'}), {skirtLen:65});
  add(SK, 'دامن A-line', FS, m => skt(m,{t:'aline',n:'دامن A-line'}), {skirtLen:70});
  add(SK, 'دامن کلوش (کامل)', FS, m => skt(m,{t:'circle',n:'دامن کلوش کامل'}), {skirtLen:75,fw:170});
  add(SK, 'دامن چین‌دار', FS, m => skt(m,{t:'pleat',pl:2,n:'دامن چین‌دار'}), {skirtLen:68});
  add(TR, 'شلوار ساده (پارچه‌ای)', FT, m => trs(m,{id:'plain-trouser',n:'شلوار ساده پارچه‌ای'}), {hem:22});
  add(TR, 'شلوار پاچه‌تنگ', FT, m => trs(m,{id:'slim-trouser',n:'شلوار پاچه‌تنگ',hm:17}), {hem:17});
  add(TR, 'شلوار پاچه‌گشاد', FT, m => trs(m,{id:'wide-trouser',n:'شلوار پاچه‌گشاد',hm:34,kn:0}), {hem:34});
  add(TR, 'شلوار بگی (گشاد)', FT, m => trs(m,{id:'baggy-trouser',n:'شلوار بگی',hm:38,ee:12}), {hem:38});
  add(TR, 'شلوار دمپا', FT, m => trs(m,{id:'flare-trouser',n:'شلوار دمپا',hm:38,kn:2}), {hem:38});
  add(TR, 'شلوار جین', FT, m => trs(m,{id:'jeans-trouser',n:'شلوار جین',hm:22}), {hem:22});
  add(TR, 'شلوارک (شورت)', FT, m => trs(m,{id:'shorts-trouser',n:'شلوارک',is:25,hm:42,kn:0}), {inseam:25,hem:42});
  add(MN, 'مانتو ساده (بدون یقه)', TF, m => top(m,{L:Lc(m),fl:4,open:2,id:'plain-manto',n:'مانتو ساده'}), {len:95,ease:12});
  add(MN, 'مانتو یقه‌دار', TF, m => top(m,{L:Lc(m),fl:4,open:2,id:'collar-manto',n:'مانتو یقه‌دار'},{k:'long'},'shirt'), {len:100,ease:14});
  add(MD_, 'پالتو مردانه', TF, m => top(m,{L:Lc(m),fl:7,open:3,id:'mens-overcoat',n:'پالتو مردانه'},{k:'long'},'shirt'), {...MAN,len:112,ease:24});
  add(MD_, 'پیراهن مردانه', TF, m => top(m,{L:Lc(m),fl:2,open:1.5,id:'mens-shirt',n:'پیراهن مردانه'},{k:'long'},'shirt'), {...MAN,len:76,ease:10});
  add(KD, 'بلوز دخترانه', TF, m => top(m,{L:Lc(m),fl:2,id:'girls-blouse',n:'بلوز دخترانه'},{k:'long'}), {...KID,len:48,ease:8},1);
  add(KD, 'پیراهن دخترانه', [...TF, 'skirtLen'], m => dress(m,{sl:1,nk:'round',id:'girls-dress',n:'بالاتنه پیراهن دخترانه'},{k:'short'},{t:'aline',fl:8,n:'دامن پیراهن دخترانه'}), {...KID,len:48,skirtLen:52,ease:8},1);

  /* پیراهن پسرانه و پیراهن سنتی: مدل مستقل با بلوک بالاتنهٔ کامل. */
  add(KD, 'پیراهن پسرانه', TF,
    m => top(m, { L: Lc(m), fl: 2, open: 1.5, id: 'boy-shirt', n: 'پیراهن پسرانه' }, { k: 'long' }, 'shirt'),
    { ...KID, len: 54, ease: 8 }, 1);
  add(WT, 'پیراهن سنتی', TF,
    m => top(m, { L: Lc(m), fl: 2, open: 1.5, id: 'traditional-shirt', n: 'پیراهن سنتی' }, { k: 'long' }, 'shirt'),
    { len: 72, ease: 12 });


  /* بادی زنانه و نوزادی: بالاتنهٔ متصل به فاق؛ تمام ابعاد بر حسب cm. */
  const bodysuitGusset = (m, id, name) => {
    const w = Math.max(8, m.hip * .22), h = Math.max(8, m.rise);
    return [{ id, name, note: 'قطعه فاق بادی · برای هر لباس یک مجموعه', fold: false,
      pts: [[0,0],[w,0],[w-2,h*.48],[w*.5,h],[2,h*.48]],
      inner: [], grain: [[w*.5,3],[w*.5,h-3]], notches: [[w*.5,0]],
      dims: [{a:[0,0],b:[w,0],d:3,c:'عرض فاق'},{a:[w*.5,0],b:[w*.5,h],d:3,c:'طول فاق'}] }];
  };
  add(WT, 'بادی زنانه', [...TF, 'rise'],
    m => [...top(m,{L:Lc(m),fl:1,sl:1,nk:'scoop',id:'w-bodysuit',n:'بادی زنانه'},{k:'short'}), ...bodysuitGusset(m,'w-bodysuit-gusset','فاق بادی زنانه')],
    {len:58,ease:6});
  add(KD, 'بادی نوزاد', [...TF, 'rise'],
    m => [...top(m,{L:Lc(m),fl:1,sl:1,nk:'round',id:'k-bodysuit',n:'بادی نوزاد'},{k:'short'}), ...bodysuitGusset(m,'k-bodysuit-gusset','فاق بادی نوزاد')],
    {...KID,len:38,ease:8},1);

  /* سرهمی و لباس خواب نوزاد: مسیر مستقل بالاتنه + پایین‌تنه، همه اندازه‌ها cm. */
  add(KD, 'سرهمی نوزاد', [...TF, 'rise', 'skirtLen'],
    m => [...top(m, { L: Lc(m), fl: 1, id: 'baby-romper-top', n: 'بالاتنه سرهمی نوزاد' }, { k: 'short' }),
      rc('baby-romper-short', 'پایین‌تنه کوتاه سرهمی نوزاد', Math.max(12, m.hip * .52), m.skirtLen, '۲ عدد'),
      ...bodysuitGusset(m, 'baby-romper-gusset', 'فاق سرهمی نوزاد')],
    { ...KID, len: 38, rise: 16, skirtLen: 18, ease: 8 }, 1);
  add(KD, 'لباس خواب نوزاد', [...TF, ...FT],
    m => [...top(m, { L: Lc(m), fl: 1, id: 'baby-sleep-top', n: 'بالاتنه لباس خواب نوزاد' }, { k: 'long' }),
      ...trs(m, { id: 'baby-sleep-pants', n: 'شلوار لباس خواب نوزاد', hm: 12 })],
    { ...KID, len: 42, rise: 16, inseam: 28, hem: 12, ease: 8 }, 1);

  /* کت‌وشلوار مردانه: کت و شلوار مستقل؛ سه‌تکه یک جلیقهٔ جدا نیز دارد. */
  add(MD_, 'کت‌وشلوار مردانه', [...TF, ...FT],
    m => [
      ...top(m, { L: Lc(m), fl: 3, open: 3, id: 'mens-suit-jacket', n: 'کت کت‌وشلوار' }, { k: 'long' }, 'lapel'),
      ...trs(m, { id: 'mens-suit-trousers', n: 'شلوار کت‌وشلوار', ee: 4, hm: 22 })
    ],
    { ...MAN, len: 78, ease: 14 }, 0);
  add(MD_, 'کت‌وشلوار سه‌تکه', [...TF, ...FT],
    m => [
      ...top(m, { L: Lc(m), fl: 3, open: 3, id: 'mens-three-piece-jacket', n: 'کت سه‌تکه' }, { k: 'long' }, 'lapel'),
      ...trs(m, { id: 'mens-three-piece-trousers', n: 'شلوار سه‌تکه', ee: 4, hm: 22 }),
      ...top(m, { L: Lc(m) * .72, sl: 1, nk: 'v', open: 2, id: 'mens-three-piece-vest', n: 'جلیقه سه‌تکه' }, null)
    ],
    { ...MAN, len: 78, ease: 14 }, 0);



  /* لباس‌های خاص و کاربردی؛ هر مدل با قطعات متناسب و اندازه‌های cm تولید می‌شود. */
  add(OP, 'ست ورزشی', [...TF, ...FT], m => [
    ...top(m,{L:Lc(m),fl:1,id:'sports-top',n:'بالاتنه ورزشی'},{k:'short'}),
    ...trs(m,{id:'sports-pants',n:'شلوار ورزشی',ee:6,hm:24,kn:2}),
    rc('sports-waistband','کمرکش ورزشی',m.waist+10,7,'۱ عدد')
  ], {len:58,ease:12,hem:24});
  add(OP, 'ست باشگاهی', [...TF, ...FT], m => [
    ...top(m,{L:Lc(m)*.72,fl:0,id:'gym-top',n:'نیم‌تنه باشگاهی'},{k:'short'}),
    ...trs(m,{id:'gym-leggings',n:'لگ باشگاهی',ee:-3,hm:24,kn:3}),
  ], {len:42,ease:6,hem:24});
  add(OP, 'لباس خواب و راحتی', [...TF, ...FT], m => [
    ...top(m,{L:Lc(m),fl:3,id:'pajama-top',n:'بلوز لباس خواب'},{k:'long'},'shirt'),
    ...trs(m,{id:'pajama-pants',n:'شلوار لباس خواب',ee:8,hm:18,kn:0}),
    rc('pajama-pocket','جیب لباس خواب',16,18,'۲ عدد')
  ], {len:68,ease:14,hem:18});
  add(OP, 'روبدوشامبر', TF, m => [
    ...top(m,{L:Lc(m),fl:14,open:10,id:'robe-body',n:'بدنه روبدوشامبر'},{k:'long'},'band'),
    rc('robe-belt','کمربند روبدوشامبر',m.waist*1.8,8,'۱ عدد'),
    rc('robe-pocket','جیب روبدوشامبر',18,20,'۲ عدد')
  ], {len:112,ease:24});
  add(OP, 'لباس بارداری', [...TF,'skirtLen'], m => [
    ...top(m,{L:Lc(m),fl:8,id:'maternity-bodice',n:'بالاتنه آزاد بارداری'},{k:'q3'}),
    ...skt(m,{t:'pleat',pl:2.8,n:'دامن چین‌دار بارداری'})
  ], {len:62,skirtLen:92,ease:28});
  add(OP, 'لباس سایز بزرگ', [...TF,'skirtLen'], m => [
    ...top(m,{L:Lc(m),fl:12,id:'plus-size-bodice',n:'بالاتنه سایز بزرگ'},{k:'long'}),
    ...skt(m,{t:'aline',fl:20,n:'دامن فون سایز بزرگ'})
  ], {len:76,skirtLen:88,ease:24});
  add(OP, 'لباس فرم اداری', [...TF,...FT], m => [
    ...top(m,{L:Lc(m),fl:2,open:1.5,id:'office-uniform-top',n:'مانتو یا پیراهن فرم'},{k:'long'},'shirt'),
    ...trs(m,{id:'office-uniform-trousers',n:'شلوار فرم اداری',ee:3,hm:22})
  ], {len:82,ease:12,hem:22});
  add(OP, 'لباس مدرسه', [...TF,'skirtLen'], m => [
    ...top(m,{L:Lc(m),fl:2,id:'school-dress-top',n:'بالاتنه لباس مدرسه'},{k:'long'},'shirt'),
    ...skt(m,{t:'aline',fl:8,n:'دامن لباس مدرسه'})
  ], {len:58,skirtLen:62,ease:10},1);
  add(OP, 'لباس کار', [...TF,...FT], m => [
    ...top(m,{L:Lc(m),fl:4,open:1.5,id:'workwear-top',n:'روپوش کار'},{k:'long'},'shirt'),
    ...trs(m,{id:'workwear-trousers',n:'شلوار کار',ee:8,hm:24})
  ], {len:88,ease:18,hem:24});
  add(WT, 'لباس آشپزی', TF, m => [
    ...top(m,{L:Lc(m),fl:2,open:1.5,id:'chef-jacket',n:'کت آشپزی دکمه‌دار'},{k:'long'},'shirt'),
    rc('chef-apron','پیش‌بند آشپزی',m.bust*.9,62,'۱ عدد'),
    rc('chef-hat-band','نوار کلاه آشپزی',m.head||58,5,'۱ عدد')
  ], {len:76,ease:14});
  add(WT, 'روپوش پزشکی', TF, m => [
    ...top(m,{L:Lc(m),fl:3,open:2,id:'medical-coat',n:'روپوش پزشکی'},{k:'long'},'shirt'),
    rc('medical-pocket','جیب روپوش',16,18,'۳ عدد')
  ], {len:92,ease:16});
  add(OP, 'لباس نمایش و تئاتر', [...TF,'skirtLen'], m => [
    ...top(m,{L:Lc(m),fl:10,open:4,id:'theatre-costume-top',n:'بالاتنه لباس نمایشی'},{k:'long'}),
    ...skt(m,{t:'circle',fl:26,n:'دامن نمایشی کلوش'}),
    rc('costume-corset-facing','سجاف و لایی تزئینی',m.bust*.7,10,'۲ عدد')
  ], {len:64,skirtLen:92,ease:16});
  add(OP, 'لباس رقص', [...TF,'skirtLen'], m => [
    ...top(m,{L:Lc(m)*.72,fl:0,id:'dance-bodice',n:'بالاتنه لباس رقص'},{k:'short'}),
    ...skt(m,{t:'circle',fl:34,n:'دامن رقص کلوش'}),
    rc('dance-waistband','کمربند دامن رقص',m.waist+8,6,'۱ عدد')
  ], {len:42,skirtLen:72,ease:8});
  add(OP, 'لباس مذهبی و پوشش بلند', TF, m => [
    ...top(m,{L:Lc(m),fl:18,open:2,id:'religious-long-cover',n:'پوشش بلند آزاد'},{k:'long'},'band'),
    rc('religious-head-opening','نوار دور یقه',m.neck+8,5,'۱ عدد')
  ], {len:140,ease:30});
  add(OP, 'چادر', ['shoulder','len'], m => {
    const width=Math.max(150,m.shoulder*4.4), length=m.len;
    return [
      rc('chador-main','بدنه اصلی چادر',width,length,'۱ پنل بزرگ؛ خط وسط روی دولای بسته'),
      rc('chador-face','نقاب یا قاب صورت',Math.max(32,m.shoulder),24,'۱ عدد · اختیاری')
    ];
  }, {len:220});

  /* مدل‌های مجلسی و عروس: بالاتنه و دامن مستقل؛ آستر و دنباله قطعات جدا هستند. */
  add(OP, 'لباس مجلسی ساده', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'evening-simple',skirt:'aline',flare:8,train:false}), {len:118,skirtLen:82,train:35,ease:12});
  add(OP, 'لباس شب', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'evening-gown',skirt:'aline',flare:14,train:false}), {len:132,skirtLen:96,train:45,ease:14});
  add(OP, 'لباس ماکسی', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'maxi-gown',skirt:'aline',flare:10,train:false}), {len:138,skirtLen:105,train:40,ease:10});
  add(OP, 'لباس پرنسسی', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'princess-gown',skirt:'aline',flare:30,train:false}), {len:120,skirtLen:110,train:65,ease:12});
  add(OP, 'لباس ماهی', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'mermaid-gown',skirt:'mermaid',flare:22,train:false}), {len:125,skirtLen:100,train:60,ease:12});
  add(OP, 'لباس دنباله‌دار', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'train-gown',skirt:'aline',flare:16,train:true}), {len:120,skirtLen:95,train:90,ease:12});
  add(OP, 'لباس دکلته', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'bandeau-gown',skirt:'aline',flare:18,train:false}), {len:112,skirtLen:92,train:40,ease:10});
  add(OP, 'لباس مجلسی آستین‌دار', [...TF, 'skirtLen', 'train'], m => formalGown(m,{id:'sleeved-gown',sleeves:true,skirt:'aline',flare:14,train:false}), {len:118,skirtLen:90,train:35,ease:12});
  add(OP, 'لباس نامزدی', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'engagement-gown',skirt:'aline',flare:20,train:false}), {len:115,skirtLen:88,train:45,ease:12});
  add(OP, 'پیراهن مجلسی دخترانه', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'formal-girl',skirt:'aline',flare:12,train:false}), {len:82,skirtLen:58,train:20,ease:8}, 1);
  add(OP, 'لباس عروس', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'wedding-gown',skirt:'aline',flare:30,train:true,lining:true}), {len:125,skirtLen:115,train:110,ease:14});
  add(OP, 'لباس عروس ماهی', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'wedding-mermaid',skirt:'mermaid',flare:24,train:true,lining:true}), {len:128,skirtLen:105,train:100,ease:14});
  add(OP, 'لباس عروس پرنسسی', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'wedding-princess',skirt:'aline',flare:34,train:true,lining:true}), {len:125,skirtLen:118,train:120,ease:14});
  add(OP, 'لباس فرمالیته', [...TS, 'skirtLen', 'train'], m => formalGown(m,{id:'civil-wedding',skirt:'aline',flare:18,train:false,lining:true}), {len:118,skirtLen:90,train:45,ease:12});

  /* پوشش‌های محلی: ست زنانهٔ بالاتنه و دامن، و ست مردانهٔ بالاتنه و شلوار. */
  add(WT, 'لباس محلی زنانه (تقریبی)', [...TF, 'skirtLen'],
    m => [
      ...top(m, { L: Lc(m), fl: 2, open: 1, id: 'women-folk-bodice', n: 'بالاتنه محلی زنانه' }, { k: 'long' }, 'shirt'),
      ...skt(m, { t: 'pleat', pl: 3, n: 'دامن محلی زنانه' })
    ],
    { len: 68, skirtLen: 88, ease: 14 }, 1);
  add(WT, 'لباس کردی مردانه', [...TF, ...FT],
    m => [
      ...top(m, { L: Lc(m), fl: 2, open: 2, id: 'kurdi-mens-shirt', n: 'پیراهن کردی مردانه' }, { k: 'long' }, 'shirt'),
      ...trs(m, { id: 'kurdi-mens-trousers', n: 'شلوار کردی مردانه', ee: 12, hm: 30 })
    ],
    { ...MAN, len: 76, rise: 28, inseam: 78, hem: 30, ease: 18 }, 1);

  /* لباس‌های چندتکه کودک: کت‌وشلوار، فرم مدرسه و ست خواب. */
  add(KD, 'کت‌وشلوار پسرانه', [...TF, ...FT],
    m => [
      ...top(m, { L: Lc(m), fl: 3, open: 2, id: 'boy-suit-jacket', n: 'کت پسرانه' }, { k: 'long' }, 'lapel'),
      ...trs(m, { id: 'boy-suit-trousers', n: 'شلوار کت‌وشلوار پسرانه', ee: 3, hm: 16 })
    ],
    { ...BOY, len: 62, rise: 22, inseam: 58, hem: 16, ease: 10 }, 1);
  add(KD, 'لباس فرم مدرسه', [...TF, ...FT],
    m => [
      ...top(m, { L: Lc(m), fl: 2, open: 1.5, id: 'school-uniform-top', n: 'کت یا روپوش فرم مدرسه' }, { k: 'long' }, 'shirt'),
      ...trs(m, { id: 'school-uniform-trousers', n: 'شلوار فرم مدرسه', ee: 3, hm: 16 })
    ],
    { ...BOY, len: 58, rise: 22, inseam: 56, hem: 16, ease: 10 }, 1);
  add(KD, 'لباس خواب کودک', [...TF, ...FT],
    m => [
      ...top(m, { L: Lc(m), fl: 1, id: 'child-pajama-top', n: 'بلوز لباس خواب کودک' }, { k: 'long' }),
      ...trs(m, { id: 'child-pajama-pants', n: 'شلوار لباس خواب کودک', ee: 2, hm: 16 })
    ],
    { ...BOY, len: 54, rise: 22, inseam: 54, hem: 16, ease: 12 }, 1);

  /* رفرش رابط پس از افزودن مدل‌ها؛ نام توابع با هستهٔ index.html یکسان است. */
  engines();
  tabs();
  render();
})();
