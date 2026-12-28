"""Saha görevlisinin cevaplarından noktanın önceliğini hesaplar (#110).

Görevli önceliği seçmez, gördüğünü girer. Eşikler ÖRNEKTİR; bir uzmanla belirlenmelidir (docs/08 bölüm 7).
Telefondaki `AciliyetHesabi.kt` aynı kuralı uygular; ikisi `aciliyet_ornekleri.json` ile test edilir.
"""
from __future__ import annotations

from typing import TYPE_CHECKING

if TYPE_CHECKING:
    from ..models import AciliyetCevaplari

# Örnek eşikler
SU_KRITIK_SAAT = 6
SU_YUKSEK_SAAT = 24
HASSAS_YUKSEK_ORAN = 0.2
YARDIM_YUKSEK_SAAT = 24


def aciliyet_hesapla(kisi: int, c: AciliyetCevaplari) -> tuple[str, list[str]]:
    """(öncelik, gerekçe kodları). Gerekçeler yalnızca seçilen düzeyin nedenleridir."""
    kritik = []
    if c.su_saat < SU_KRITIK_SAAT:
        kritik.append("su_6")
    if c.ilac_yarali > 0:
        kritik.append("ilac_yarali")
    if c.barinak == "acikta" and c.soguk:
        kritik.append("acikta_soguk")
    if kritik:
        return "kritik", kritik

    yuksek = []
    if c.su_saat < SU_YUKSEK_SAAT:
        yuksek.append("su_24")
    if c.hassas > 0 and (kisi == 0 or c.hassas / kisi >= HASSAS_YUKSEK_ORAN):
        yuksek.append("hassas_20")
    if c.barinak == "acikta":
        yuksek.append("acikta")
    if c.barinak == "gecici" and c.soguk:
        yuksek.append("gecici_soguk")
    if c.son_yardim_saat is None:
        yuksek.append("yardim_hic")
    elif c.son_yardim_saat >= YARDIM_YUKSEK_SAAT:
        yuksek.append("yardim_24")
    if yuksek:
        return "yuksek", yuksek
    return "normal", []
