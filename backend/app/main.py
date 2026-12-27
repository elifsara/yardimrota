"""YardımRota API iskeleti. Sözleşme: docs/07-api-sozlesmesi.md

Sorumlu: Kübra (API, veritabanı). Planlama fonksiyonları app/planlama/ altında, sorumlu Rümeysa.
TODO işaretli uçlar İP-3 kapsamında doldurulacak.
"""
from fastapi import FastAPI, HTTPException

from .models import PlanIstegi, Senaryo

app = FastAPI(title="YardımRota", version="0.1.0")

# Geçici bellek içi depo; İP-3'te SQLite'a taşınacak.
SENARYOLAR: dict[str, Senaryo] = {}


@app.get("/saglik")
def saglik() -> dict:
    return {"durum": "ayakta"}


@app.post("/senaryolar")
def senaryo_yukle(senaryo: Senaryo) -> dict:
    SENARYOLAR[senaryo.id] = senaryo
    return {"senaryo_id": senaryo.id}


@app.get("/senaryolar/{senaryo_id}")
def senaryo_getir(senaryo_id: str) -> Senaryo:
    if senaryo_id not in SENARYOLAR:
        raise HTTPException(404, detail={"hata": "senaryo_bulunamadi", "mesaj": f"{senaryo_id} yok"})
    return SENARYOLAR[senaryo_id]


@app.post("/planlar", status_code=501)
def plan_uret(istek: PlanIstegi) -> dict:
    # TODO (İP-3): Aşama 1 dağıtım + Aşama 2 CVRP + metrikler
    raise HTTPException(501, detail={"hata": "henuz_yok", "mesaj": "Planlama motoru İP-3'te gelecek"})


# TODO (İP-3): /ihtiyaclar, /yol-kapanmalari, /teslimatlar, /planlar/{id}, rota uçları
