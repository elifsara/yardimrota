"""Aciliyet: öncelik saha cevaplarından hesaplanır (#110)."""
import json
from pathlib import Path

import pytest
from test_api import ihtiyac, yuklu  # noqa: F401  (yuklu: ornek senaryoyu yükler)

from app.models import AciliyetCevaplari, IhtiyacKaydi
from app.planlama.aciliyet import aciliyet_hesapla

ORNEKLER = json.loads((Path(__file__).parents[1] / "app/planlama/aciliyet_ornekleri.json").read_text(encoding="utf-8"))
IYI = {"su_saat": 48, "ilac_yarali": 0, "hassas": 1, "barinak": "bina", "soguk": False, "son_yardim_saat": 6}


@pytest.mark.parametrize("o", ORNEKLER, ids=[o["ad"] for o in ORNEKLER])
def test_ornekler(o):
    """Telefondaki AciliyetHesabiTest de aynı dosyayı kullanır."""
    assert aciliyet_hesapla(o["kisi"], AciliyetCevaplari(**o["cevaplar"])) == (o["oncelik"], o["gerekce"])


def test_cevap_varsa_oncelik_sunucuda_hesaplanir(istemci):
    y = istemci.post("/ihtiyaclar", json=ihtiyac(oncelik="normal", aciliyet={**IYI, "su_saat": 3}))
    assert y.status_code == 201
    assert (y.json()["oncelik"], y.json()["gerekce"]) == ("kritik", ["su_6"])
    n3 = istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]
    assert n3["oncelik"] == "kritik"
    assert n3["aciliyet"]["su_saat"] == 3


def test_cevapsiz_kayit_eskisi_gibi(istemci):
    y = istemci.post("/ihtiyaclar", json=ihtiyac(oncelik="yuksek"))
    assert "oncelik" not in y.json()
    assert istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"][2]["oncelik"] == "yuksek"


def test_hassas_kisiden_fazla_olamaz():
    with pytest.raises(ValueError):
        IhtiyacKaydi(**ihtiyac(kisi=10, aciliyet={**IYI, "hassas": 11}))


def test_bilinmeyen_barinak_reddedilir(istemci):
    assert istemci.post("/ihtiyaclar", json=ihtiyac(aciliyet={**IYI, "barinak": "otel"})).status_code == 422


def test_son_bildirim_hic_gelmediyse_bos_gelince_dolar(istemci):
    """Hiç bildirim gelmeyen nokta "sorunsuz" değil "kontrol edilecek" sayılır (#110)."""
    noktalar = lambda: {n["id"]: n for n in istemci.get("/senaryolar/ornek").json()["ihtiyac_noktalari"]}
    assert all(n["son_bildirim"] is None for n in noktalar().values())
    istemci.post("/ihtiyaclar", json=ihtiyac())
    n = noktalar()
    assert n["N03"]["son_bildirim"].startswith("2027-02-01T10:15:00")
    assert n["N01"]["son_bildirim"] is None
