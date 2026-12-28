/*
 * Herkese açık sayfanın hesabı: telefondaki YakinYerler.kt, SokakAgi.kt ve SokakHaritasi.kt'nin karşılığı (#97).
 * Aynı girdiyle telefonla aynı sonucu vermesi HerkesWebEsitlikTest ile denetlenir (örnekler: test/ornekler.json);
 * telefon tarafı değişirse bu dosya da değişir. Tarayıcıda ve Node'da çalışır. Veri © OpenStreetMap katkıcıları (ODbL).
 */

export const YASAK = Infinity;
export const EN_COK_UZAKLIK_KM = 1.0; // yola bundan uzak nokta haritanın dışındadır
export const KAPATMA_UZAKLIGI_KM = 0.1; // kapanma konumunun en çok bu kadar yakınında sokak aranır
export const KORIDOR_CEZASI = 3.0; // yardım araçlarının geçtiği sokak bu kadar kat uzun sayılır

/** Türler, sonuç sırasıyla. */
export const TURLER = ["HASTANE", "KARAKOL", "TOPLANMA", "DAGITIM", "CIKIS"];

const rad = (x) => (x * Math.PI) / 180;

/** Haversine: iki konum arasındaki uzaklık (km). */
export function kusUcusuKm(e1, b1, e2, b2) {
  const f1 = rad(e1), f2 = rad(e2);
  const h = Math.sin((f2 - f1) / 2) ** 2 + Math.cos(f1) * Math.cos(f2) * Math.sin(rad(b2 - b1) / 2) ** 2;
  return 2 * 6371.0 * Math.asin(Math.min(1.0, Math.sqrt(h)));
}

/** `GET /sokak-agi` biçimindeki ağ: { dugumler: [[enlem, boylam]], kenarlar: [[a, b, tek_yon]] }. */
export class SokakAgi {
  constructor({ dugumler, kenarlar }) {
    this.boyut = dugumler.length;
    this.enlem = Float64Array.from(dugumler, (d) => d[0]);
    this.boylam = Float64Array.from(dugumler, (d) => d[1]);
    // Komşular eklenme sırasıyla tutulur (Kotlin'deki LinkedHashMap gibi): eşit yolda aynı seçim yapılsın.
    const gidilen = Array.from({ length: this.boyut }, () => new Map());
    const bag = Array.from({ length: this.boyut }, () => new Set());
    for (const [a, b, tekYon] of kenarlar) {
      const km = kusUcusuKm(this.enlem[a], this.boylam[a], this.enlem[b], this.boylam[b]);
      gidilen[a].set(b, km);
      if (tekYon === 0) gidilen[b].set(a, km);
      bag[a].add(b);
      bag[b].add(a);
    }
    this.komsuBas = new Int32Array(this.boyut + 1);
    for (let d = 0; d < this.boyut; d++) this.komsuBas[d + 1] = this.komsuBas[d] + gidilen[d].size;
    this.komsu = new Int32Array(this.komsuBas[this.boyut]);
    this.komsuKm = new Float64Array(this.komsuBas[this.boyut]);
    for (let d = 0; d < this.boyut; d++) {
      let i = this.komsuBas[d];
      for (const [k, km] of gidilen[d]) { this.komsu[i] = k; this.komsuKm[i] = km; i++; }
    }
    this.bagli = bag.map((s) => Int32Array.from(s));
  }

  km(a, b) { return kusUcusuKm(this.enlem[a], this.boylam[a], this.enlem[b], this.boylam[b]); }

  /** En yakın düğüm ve uzaklığı (km); eşitlikte küçük numaralı düğüm. */
  enYakinDugum(e, b) {
    const olcek = Math.cos(rad(e));
    let enIyi = 0, enKucuk = Number.MAX_VALUE;
    for (let d = 0; d < this.boyut; d++) {
      const dy = this.enlem[d] - e, dx = (this.boylam[d] - b) * olcek;
      const u = dy * dy + dx * dx;
      if (u < enKucuk) { enKucuk = u; enIyi = d; }
    }
    return [enIyi, kusUcusuKm(this.enlem[enIyi], this.boylam[enIyi], e, b)];
  }

  /** Konuma en yakın sokağın iki kavşak arasındaki parçası (düğüm sırasıyla). Yakında sokak yoksa hata. */
  sokakParcasi(e, b) {
    const olcek = Math.cos(rad(e));
    const uzaklik = (p, q) => {
      const y1 = this.enlem[p] - e, x1 = (this.boylam[p] - b) * olcek;
      const dy = this.enlem[q] - e - y1, dx = (this.boylam[q] - b) * olcek - x1;
      const uzunluk = dx * dx + dy * dy;
      const t = uzunluk !== 0 ? Math.max(0, Math.min(1, -(x1 * dx + y1 * dy) / uzunluk)) : 0;
      return Math.hypot(x1 + t * dx, y1 + t * dy);
    };
    let ea = -1, eb = -1, enKucuk = Number.MAX_VALUE;
    for (let a = 0; a < this.boyut; a++) for (const k of this.bagli[a]) {
      if (a < k) { const u = uzaklik(a, k); if (u < enKucuk) { enKucuk = u; ea = a; eb = k; } }
    }
    if (ea < 0 || rad(enKucuk) * 6371.0 > KAPATMA_UZAKLIGI_KM) throw new Error(`(${e}, ${b}) yakınında sokak yok`);
    let parca = [ea, eb];
    for (let tur = 0; tur < 2; tur++) { // iki uca doğru kavşağa kadar uzat
      while (this.bagli[parca[parca.length - 1]].length === 2 && parca[0] !== parca[parca.length - 1]) {
        const onceki = parca[parca.length - 2];
        parca.push(Array.from(this.bagli[parca[parca.length - 1]]).find((x) => x !== onceki));
      }
      parca = parca.reverse();
    }
    return parca;
  }
}

/** Küçük ikili yığın; (maliyet, düğüm) sırasıyla, Kotlin'deki PriorityQueue(compareBy(first, second)) gibi. */
class Yigin {
  constructor() { this.m = []; this.d = []; }
  get bos() { return this.m.length === 0; }
  _kucuk(i, j) { return this.m[i] < this.m[j] || (this.m[i] === this.m[j] && this.d[i] < this.d[j]); }
  _degis(i, j) { [this.m[i], this.m[j]] = [this.m[j], this.m[i]]; [this.d[i], this.d[j]] = [this.d[j], this.d[i]]; }
  ekle(m, d) {
    this.m.push(m); this.d.push(d);
    let i = this.m.length - 1;
    while (i > 0) { const u = (i - 1) >> 1; if (!this._kucuk(i, u)) break; this._degis(i, u); i = u; }
  }
  al() {
    const m = this.m[0], d = this.d[0], sm = this.m.pop(), sd = this.d.pop();
    if (this.m.length) {
      this.m[0] = sm; this.d[0] = sd;
      let i = 0;
      for (;;) {
        const l = 2 * i + 1, r = l + 1; let k = i;
        if (l < this.m.length && this._kucuk(l, k)) k = l;
        if (r < this.m.length && this._kucuk(r, k)) k = r;
        if (k === i) break; this._degis(i, k); i = k;
      }
    }
    return [m, d];
  }
}

const konumAnahtari = (e, b) => `${Math.round(e * 1e6)},${Math.round(b * 1e6)}`;
const yuvarla = (x) => Math.round(x * 100) / 100;

/**
 * Bulunulan yerden her türün en yakın hedefine açık sokaklardan rota.
 * hedefler: [{ id, ad, tur, konum, durumBilinmiyor }]; kapali: [[enlem, boylam]]; koridorlar: [[[enlem, boylam]]].
 */
export class YakinYerler {
  constructor(ag, hedefler, kapali = [], koridorlar = []) {
    this.ag = ag;
    this.hedefler = hedefler.filter((h) => ag.enYakinDugum(h.konum[0], h.konum[1])[1] <= EN_COK_UZAKLIK_KM);
    this.kapali = new Set();
    for (const k of kapali) {
      const p = ag.sokakParcasi(k[0], k[1]);
      for (let i = 0; i < p.length - 1; i++) { this.kapali.add(this._a(p[i], p[i + 1])); this.kapali.add(this._a(p[i + 1], p[i])); }
    }
    this.giris = new Map();
    for (const h of this.hedefler) {
      const [d, uzak] = ag.enYakinDugum(h.konum[0], h.konum[1]);
      this.giris.set(h.id, this._acikUclar(d, uzak));
    }
    const dugum = new Map();
    for (let i = 0; i < ag.boyut; i++) dugum.set(konumAnahtari(ag.enlem[i], ag.boylam[i]), i);
    this.koridor = new Set();
    for (const cizgi of koridorlar) {
      const d = cizgi.map((k) => dugum.get(konumAnahtari(k[0], k[1]))).filter((x) => x !== undefined);
      for (let i = 0; i < d.length - 1; i++) { this.koridor.add(this._a(d[i], d[i + 1])); this.koridor.add(this._a(d[i + 1], d[i])); }
    }
  }

  _a(a, b) { return a * this.ag.boyut + b; }

  /** Düğüm kapalı sokağın içinde ya da çıkmaz ucundaysa sokağın açık uçları, değilse kendisi. */
  _acikUclar(dugum, km) {
    const ag = this.ag, uclar = new Map(), gorulen = new Set([dugum]), yigin = [[dugum, km]];
    while (yigin.length) {
      const [d, uzak] = yigin.pop();
      if (ag.bagli[d].length > 2 || Array.from(ag.bagli[d]).some((k) => !this.kapali.has(this._a(d, k)))) {
        uclar.set(d, uzak);
        continue;
      }
      for (const k of ag.bagli[d]) if (!gorulen.has(k)) { gorulen.add(k); yigin.push([k, uzak + ag.km(d, k)]); }
    }
    return uclar;
  }

  /** Her tür için en yakın hedef: [{ hedef, km, koridorKm, cizgi }], TURLER sırasıyla. Ağın dışındaysa boş. */
  enYakinlar(enlem, boylam) {
    const ag = this.ag;
    const [bas, uzak] = ag.enYakinDugum(enlem, boylam);
    if (uzak > EN_COK_UZAKLIK_KM) return [];
    const maliyet = new Float64Array(ag.boyut).fill(YASAK);
    const km = new Float64Array(ag.boyut).fill(YASAK);
    const onceki = new Int32Array(ag.boyut).fill(-1);
    const bitti = new Uint8Array(ag.boyut);
    const kuyruk = new Yigin();
    maliyet[bas] = uzak; km[bas] = uzak; kuyruk.ekle(uzak, bas);
    while (!kuyruk.bos) {
      const [m, d] = kuyruk.al();
      if (bitti[d]) continue;
      bitti[d] = 1;
      for (let i = ag.komsuBas[d]; i < ag.komsuBas[d + 1]; i++) {
        const k = ag.komsu[i];
        if (this.kapali.has(this._a(d, k))) continue;
        const ceza = this.koridor.has(this._a(d, k)) ? KORIDOR_CEZASI : 1.0;
        const yeni = m + ag.komsuKm[i] * ceza;
        if (yeni < maliyet[k]) { maliyet[k] = yeni; km[k] = km[d] + ag.komsuKm[i]; onceki[k] = d; kuyruk.ekle(yeni, k); }
      }
    }
    const enIyi = new Map();
    for (const h of this.hedefler) {
      let son = -1, m = YASAK, kalan = 0;
      for (const [d, ek] of this.giris.get(h.id)) if (maliyet[d] + ek < m) { m = maliyet[d] + ek; son = d; kalan = ek; }
      if (son === -1) continue;
      const dugumler = [];
      for (let x = son; x !== -1; x = onceki[x]) dugumler.push(x);
      dugumler.reverse();
      let koridorKm = 0;
      for (let i = 0; i < dugumler.length - 1; i++) if (this.koridor.has(this._a(dugumler[i], dugumler[i + 1]))) koridorKm += ag.km(dugumler[i], dugumler[i + 1]);
      const cizgi = [[enlem, boylam], ...dugumler.map((x) => [ag.enlem[x], ag.boylam[x]]), h.konum];
      const mevcut = enIyi.get(h.tur);
      if (mevcut === undefined || m < mevcut[0]) enIyi.set(h.tur, [m, { hedef: h, km: yuvarla(km[son] + kalan), koridorKm: yuvarla(koridorKm), cizgi }]);
    }
    return TURLER.filter((t) => enIyi.has(t)).map((t) => enIyi.get(t)[1]);
  }
}

/** Senaryodan hedef listesi; telefondaki HerkesViewModel.hedefler ile aynı sıra. */
export function hedefler(s) {
  const tur = { hastane: "HASTANE", karakol: "KARAKOL" };
  return [
    ...(s.onemli_yerler || []).filter((y) => tur[y.tur]).map((y) => ({ id: y.id, ad: y.ad, tur: tur[y.tur], konum: y.konum, durumBilinmiyor: y.durum !== "acik" })),
    ...s.ihtiyac_noktalari.map((n) => ({ id: n.id, ad: n.ad, tur: "TOPLANMA", konum: n.konum })),
    ...s.depolar.map((d) => ({ id: d.id, ad: d.ad, tur: "DAGITIM", konum: d.konum })),
    ...(s.sehir_cikislari || []).map((c) => ({ id: c.id, ad: c.ad, tur: "CIKIS", konum: c.konum })),
  ];
}
