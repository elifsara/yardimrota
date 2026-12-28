"""Senaryo veri modelleri. Biçim: data/README.md"""
from datetime import datetime
from typing import Annotated, Literal
from uuid import UUID

from pydantic import BaseModel, Field, model_validator

Oncelik = Literal["kritik", "yuksek", "normal"]
Konum = tuple[float, float]  # (enlem, boylam)
YolAgi = Literal["kus_ucusu", "sokak"]  # mesafe hesabı: kuş uçuşu × yol katsayısı ya da gerçek sokaklar
Miktar = Annotated[float, Field(ge=0, allow_inf_nan=False)]


class Depo(BaseModel):
    id: str
    ad: str
    konum: Konum
    stok: dict[str, Miktar]


class AciliyetCevaplari(BaseModel):
    """Saha görevlisinin gördükleri (#110); öncelik bunlardan hesaplanır (planlama/aciliyet.py)."""
    su_saat: float = Field(ge=0, allow_inf_nan=False)  # güvenli içme suyu (şişe, dağıtılan) kaç saat yeter
    ilac_yarali: int = Field(ge=0)  # ilacı biten hasta ya da yaralı kişi sayısı
    hassas: int = Field(ge=0)  # bebek, yaşlı, engelli sayısı
    barinak: Literal["acikta", "gecici", "bina"]
    soguk: bool  # hava soğuk ya da yağışlı
    son_yardim_saat: float | None = Field(default=None, ge=0, allow_inf_nan=False)  # None: hiç gelmedi


class IhtiyacNoktasi(BaseModel):
    id: str
    ad: str
    konum: Konum
    kisi: int = Field(ge=0)
    oncelik: Oncelik
    talep: dict[str, Miktar]
    aciliyet: AciliyetCevaplari | None = None  # son bildirilen cevaplar (#110)
    son_bildirim: datetime | None = None  # son uygulanan ihtiyaç bildirimi; None: hiç gelmedi, kontrol edilecek


class Arac(BaseModel):
    id: str
    depo: str
    kapasite_kg: float = Field(gt=0)
    hiz_kmsa: float = Field(gt=0)


class OnemliYer(BaseModel):
    """Herkese açık ekranda gösterilen temsili hastane ya da karakol (#97). Gerçek kurum bilgisi değildir."""
    id: str
    ad: str
    tur: Literal["hastane", "karakol"]
    konum: Konum
    durum: Literal["acik", "bilinmiyor"] = "bilinmiyor"


class SehirCikisi(BaseModel):
    """Komşu şehre çıkan yolun şehir sınırındaki noktası (temsili)."""
    id: str
    ad: str
    konum: Konum


class Senaryo(BaseModel):
    id: str
    ad: str
    malzemeler: dict[str, Annotated[float, Field(gt=0)]]  # malzeme kodu -> birim ağırlık (kg)
    depolar: list[Depo]
    ihtiyac_noktalari: list[IhtiyacNoktasi]
    araclar: list[Arac]
    yol_agi: YolAgi = "kus_ucusu"
    kapali_yollar: list[tuple[str, str]] = []  # yalnızca kus_ucusu: [nokta_a, nokta_b] çiftleri
    kapali_sokaklar: list[Konum] = []  # yalnızca sokak: kapanan yerlerin konumları
    yogun_sokaklar: list[Konum] = []  # yalnızca sokak: yoğun bildirilen yerler (#121); kapanmaz, yavaş sayılır
    varsayimlar: dict[str, float] = {}
    onemli_yerler: list[OnemliYer] = []  # herkese açık ekran (#97); planlamada kullanılmaz
    sehir_cikislari: list[SehirCikisi] = []
    guvensiz_noktalar: list[str] = []  # güvensiz bildirilen noktalar (#109); araç gönderilmez

    @model_validator(mode="after")
    def kimlikler_tutarli(self) -> "Senaryo":
        depo_idleri = {d.id for d in self.depolar}
        tum_idler = depo_idleri | {n.id for n in self.ihtiyac_noktalari}
        if len(tum_idler) != len(self.depolar) + len(self.ihtiyac_noktalari):
            raise ValueError("Depo ve nokta kimlikleri benzersiz olmalı")
        diger = [y.id for y in self.onemli_yerler] + [c.id for c in self.sehir_cikislari]
        if len(set(diger)) != len(diger) or set(diger) & tum_idler:
            raise ValueError("Önemli yer ve şehir çıkışı kimlikleri benzersiz olmalı")
        if len({a.id for a in self.araclar}) != len(self.araclar):
            raise ValueError("Araç kimlikleri benzersiz olmalı")
        for a in self.araclar:
            if a.depo not in depo_idleri:
                raise ValueError(f"{a.id} aracının deposu yok: {a.depo}")
        if self.yol_agi == "sokak" and self.kapali_yollar:
            raise ValueError("Sokak ağında kapalı yol nokta çiftiyle değil, kapali_sokaklar ile konumla verilir")
        if self.yol_agi == "kus_ucusu" and self.yogun_sokaklar:
            raise ValueError("yogun_sokaklar yalnızca yol_agi \"sokak\" olan senaryoda kullanılır")
        if self.yol_agi == "kus_ucusu" and self.kapali_sokaklar:
            raise ValueError("kapali_sokaklar yalnızca yol_agi \"sokak\" olan senaryoda kullanılır")
        nokta_idleri = {n.id for n in self.ihtiyac_noktalari}
        for n in self.guvensiz_noktalar:
            if n not in nokta_idleri:
                raise ValueError(f"Güvensiz noktada bilinmeyen kimlik: {n}")
        for x, y in self.kapali_yollar:
            if x not in tum_idler or y not in tum_idler:
                raise ValueError(f"Kapalı yolda bilinmeyen kimlik: {x}-{y}")
        malzemeler = set(self.malzemeler)
        for kayit in [*self.depolar, *self.ihtiyac_noktalari]:
            miktarlar = kayit.stok if isinstance(kayit, Depo) else kayit.talep
            bilinmeyen = set(miktarlar) - malzemeler
            if bilinmeyen:
                raise ValueError(f"{kayit.id} bilinmeyen malzeme içeriyor: {bilinmeyen}")
        return self


class PlanIstegi(BaseModel):
    senaryo_id: str
    yontem: Literal["basit", "optimize"] = "optimize"


class SahaKaydi(BaseModel):
    """Mobilden gelen her kayıt; aynı cihaz_kayit_id ikinci kez işlenmez."""
    cihaz_kayit_id: UUID
    zaman: datetime


class IhtiyacKaydi(SahaKaydi):
    senaryo_id: str
    nokta_id: str
    kisi: int = Field(ge=0)
    oncelik: Oncelik
    talep: dict[str, Miktar]
    aciliyet: AciliyetCevaplari | None = None  # varsa öncelik sunucuda bundan hesaplanır, `oncelik` yok sayılır

    @model_validator(mode="after")
    def _aciliyet_kisiyi_asmaz(self):
        a = self.aciliyet
        if a is not None and (a.ilac_yarali > self.kisi or a.hassas > self.kisi):
            raise ValueError("Hasta, yaralı ya da hassas kişi sayısı toplam kişiden fazla olamaz")
        return self


class YolKapanmasi(SahaKaydi):
    """Sokak ağlı senaryoda `konum` (kapanan yer), kuş uçuşu senaryoda `a` ve `b` (iki nokta arası yol)."""
    senaryo_id: str
    a: str | None = None
    b: str | None = None
    konum: Konum | None = None

    @model_validator(mode="after")
    def tek_bicim(self) -> "YolKapanmasi":
        if (self.konum is None) == (self.a is None or self.b is None):
            raise ValueError("Ya konum ya da a ve b verilmeli")
        return self


class YolYogunlugu(SahaKaydi):
    """Sokak yoğun ([yogun] True) ya da yoğunluk bitti (#121). Konum sokak ağında en yakın sokağı seçer."""
    senaryo_id: str
    konum: Konum
    yogun: bool = True


class NoktaGuvenligi(SahaKaydi):
    """Nokta güvensiz (`guvenli` false) ya da yeniden güvenli bildirildi (#109)."""
    senaryo_id: str
    nokta_id: str
    guvenli: bool


class TeslimatKaydi(SahaKaydi):
    plan_id: str
    arac_id: str
    nokta_id: str
    teslim_edilen: dict[str, Miktar]


class CihazAnahtarKaydi(BaseModel):
    """Telefonun telsiz imza anahtarı (#96). `acik_anahtar`: X.509 biçiminde ECDSA P-256 açık anahtar, base64."""
    acik_anahtar: str
    rol: Literal["saha", "sofor", "koordinator"]
