"""Telefon gerektirmeyen S1 provası. Gerçek T3/T4 kabul testlerinin yerine geçmez."""
import csv
import json
import os
import sqlite3
from multiprocessing import get_context
from shutil import copyfile
import sys
from contextlib import closing
from itertools import pairwise
from pathlib import Path
from tempfile import TemporaryDirectory
from time import perf_counter
from uuid import uuid4

DATA = Path(__file__).resolve().parent
sys.path.insert(0, str(DATA.parent / "backend"))


def gonder(api, yol, veri, kod=200):
    yanit = api.post(yol, json=veri)
    if yanit.status_code != kod:
        raise RuntimeError(f"{yol}: {yanit.status_code}, {yanit.text[:200]}")
    return yanit.json()


def kayit(**veri):
    return dict(cihaz_kayit_id=str(uuid4()), zaman="2026-12-28T12:00:00+03:00", **veri)


def say(db):
    with closing(sqlite3.connect(db)) as bag:
        return dict(bag.execute("SELECT cihaz_kayit_id, count(*) FROM saha_kayitlari GROUP BY cihaz_kayit_id"))


def istemci(db):
    os.environ["YARDIMROTA_DB"] = str(db)
    from fastapi.testclient import TestClient
    from app.main import app
    return TestClient(app)


def kayit_provasi(klasor, ad, istekler, tekrar):
    db = klasor / f"{ad}.db"
    beklenen = {k["cihaz_kayit_id"]: 1 for _, k in istekler}
    assert len(beklenen) == 20
    if tekrar:
        assert say(db) == beklenen
    else:
        copyfile(klasor / "s1.db", db)
        assert not say(db)
    durum = "zaten_islendi" if tekrar else "islendi"
    with istemci(db) as api:
        for yol, k in (reversed(istekler) if tekrar else istekler):
            cevap = gonder(api, yol, k, 200 if tekrar else 201)
            assert cevap["cihaz_kayit_id"] == k["cihaz_kayit_id"] and cevap["durum"] == durum
    assert say(db) == beklenen
    with closing(sqlite3.connect(db)) as bag:
        assert bag.execute("SELECT count(*) FROM teslimatlar").fetchone()[0] == int(ad == "karma")
    print(ad, "20/20", durum, file=sys.stderr)


def sokaklar(ilk):
    from app.planlama import sokak_parcasi
    gorulen = set()
    for durak in ilk["duraklar"]:
        for x, y in pairwise(durak["yol_cizgisi"][1:-1]):
            orta = [(a + b) / 2 for a, b in zip(x, y)]
            parca = sokak_parcasi(orta)
            yasak = {frozenset((tuple(a), tuple(b))) for a, b in pairwise(parca)}
            if yasak & gorulen or frozenset((tuple(x), tuple(y))) not in yasak:
                continue
            gorulen.update(yasak)
            yield orta, yasak


def zamanla(klasor, yol, ilk, api):
    tablo = csv.writer(sys.stdout, lineterminator="\n")
    tablo.writerow(["deneme", "enlem", "boylam", "post_ms", "rota_get_ms", "toplam_ms", "surum"])
    for i, (orta, yasak) in enumerate(sokaklar(ilk), 1):
        kopya = klasor / f"deneme-{i}.db"
        copyfile(klasor / "s1.db", kopya)
        os.environ["YARDIMROTA_DB"] = str(kopya)
        veri = kayit(senaryo_id="s1", konum=orta)
        basla = perf_counter()
        sonuc = gonder(api, "/yol-kapanmalari", veri, 201)
        ara = perf_counter()
        yeni = api.get(yol).raise_for_status().json()
        son = perf_counter()
        assert "A1" in sonuc["etkilenen_araclar"] and yeni["surum"] == ilk["surum"] + 1
        assert yeni["duraklar"] != ilk["duraklar"]
        assert sorted(d["nokta_id"] for d in yeni["duraklar"]) == sorted(d["nokta_id"] for d in ilk["duraklar"])
        for d in yeni["duraklar"]:
            assert not any(frozenset(map(tuple, k)) in yasak for k in pairwise(d["yol_cizgisi"][1:-1]))
        tablo.writerow([i, *orta, round((ara-basla)*1000), round((son-ara)*1000),
                        round((son-basla)*1000), yeni["surum"]])
        sys.stdout.flush()
        if i == 10:
            return
    raise RuntimeError("10 farklı sokak bulunamadı")


def calistir(klasor, tekrar):
    dosya = klasor / "istekler.json"
    if not tekrar:
        s = json.loads((DATA / "senaryolar/s1-temel.json").read_bytes())
        with istemci(klasor / "s1.db") as api:
            gonder(api, "/senaryolar", s)
            plan = gonder(api, "/planlar", dict(senaryo_id="s1", yontem="optimize"))
            yol = f"/planlar/{plan['plan_id']}/araclar/A1/rota"
            ilk = api.get(yol).raise_for_status().json()
            zamanla(klasor, yol, ilk, api)
        ihtiyac = [("/ihtiyaclar", kayit(senaryo_id="s1", nokta_id=n["id"], kisi=n["kisi"],
                                          oncelik=n["oncelik"], talep=n["talep"]))
                   for n in s["ihtiyac_noktalari"]]
        orta, _ = next(sokaklar(ilk))
        d = ilk["duraklar"][0]
        karma = ihtiyac[:18] + [
            ("/yol-kapanmalari", kayit(senaryo_id="s1", konum=orta)),
            ("/teslimatlar", kayit(plan_id=plan["plan_id"], arac_id="A1",
                                   nokta_id=d["nokta_id"], teslim_edilen=d["yuk"])),
        ]
        dosya.write_text(json.dumps(dict(ihtiyac=ihtiyac, karma=karma)))
    for ad, istekler in json.loads(dosya.read_text()).items():
        kayit_provasi(klasor, ad, istekler, tekrar)


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Kontroller için Python -O olmadan çalıştırın.")
    with TemporaryDirectory() as tmp:
        for tekrar in (False, True):
            islem = get_context("spawn").Process(target=calistir, args=(Path(tmp), tekrar))
            islem.start()
            islem.join()
            if islem.exitcode:
                raise SystemExit(islem.exitcode)
