#!/usr/bin/env python3
"""
Guía Genio · Recolector de place_id de Google Places (New) con tope duro.

Qué hace
--------
Recorre las 14 ciudades de Guía Genio × 7 rubros con Text Search (New) y guarda
SOLO el `place_id` de cada comercio (field mask `places.id,nextPageToken`, que
corresponde a la variante "IDs Only" de Text Search). Teléfono, web, horarios,
etc. NO se piden ni se guardan: la app los pide en vivo con Place Details
cuando alguien abre una ficha.

Por qué solo IDs
----------------
Los términos de Google Maps Platform restringen almacenar/cachear contenido de
Places; el place_id es la excepción documentada. Verificá igual los términos y
la tabla de precios vigentes antes de correrlo a escala: no los puedo
garantizar desde acá. Google también recomienda refrescar los place_id con más
de ~12 meses (por eso se guarda `first_seen`).

Topes de seguridad (se cortan solos)
------------------------------------
  --max-requests N     tope por corrida (default 100)
  --monthly-budget N   tope por mes calendario UTC, persistido en el state file
                       (default 1000)
Cada intento HTTP (incluidos los reintentos) cuenta como request.

Uso
---
  export GOOGLE_MAPS_API_KEY="..."          # clave restringida (API + package/IP)
  python places_ids_sync.py --dry-run       # no llama a la API; muestra el plan
  python places_ids_sync.py                 # corre hasta completar o topar
  python places_ids_sync.py --cities general_roca,allen --max-requests 40

Se puede cortar y reanudar: el avance queda en places_state.json. Un par
(ciudad, rubro) se marca como hecho solo cuando terminan sus páginas; si el tope
corta a la mitad, ese par se repite desde la página 1 en la próxima corrida
(los IDs se deduplican igual).

Salida (carpeta --out, default ./out)
-------------------------------------
  places_ids.json   {place_id: {city_ids, category_ids, first_seen}}
  places_ids.csv    place_id, city_ids, category_ids, first_seen

Solo librería estándar de Python 3.9+. La clave se lee de la variable de entorno
y nunca se imprime ni se guarda.
"""

from __future__ import annotations

import argparse
import csv
import json
import os
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

ENDPOINT = "https://places.googleapis.com/v1/places:searchText"
FIELD_MASK = "places.id,nextPageToken"  # IDs Only: no agregar campos acá

# id, nombre, provincia, lat, lng, radio en metros (mismos valores que LocalityRegion.kt)
CITIES = [
    ("neuquen_capital", "Neuquén Capital", "Neuquén", -38.9516, -68.0591, 11000.0),
    ("cipolletti", "Cipolletti", "Río Negro", -38.9339, -67.9903, 8500.0),
    ("plottier", "Plottier", "Neuquén", -38.9667, -68.2333, 7500.0),
    ("centenario", "Centenario", "Neuquén", -38.8294, -68.1322, 7500.0),
    ("anelo", "Añelo", "Neuquén", -38.3533, -68.7867, 9000.0),
    ("rincon_de_los_sauces", "Rincón de los Sauces", "Neuquén", -37.3894, -68.9247, 8000.0),
    ("general_roca", "General Roca", "Río Negro", -39.0333, -67.5833, 9500.0),
    ("allen", "Allen", "Río Negro", -38.9775, -67.8272, 7000.0),
    ("cinco_saltos", "Cinco Saltos", "Río Negro", -38.8225, -68.0628, 7000.0),
    ("cutral_co", "Cutral Co", "Neuquén", -38.9344, -69.2303, 7500.0),
    ("plaza_huincul", "Plaza Huincul", "Neuquén", -38.9333, -69.1889, 7000.0),
    ("villa_regina", "Villa Regina", "Río Negro", -39.1000, -67.0667, 7500.0),
    ("zapala", "Zapala", "Neuquén", -38.9022, -70.0650, 7500.0),
    ("san_martin", "San Martín de los Andes", "Neuquén", -40.1579, -71.3534, 8500.0),
]

# category_id, texto de búsqueda (mismos rubros que GooglePlacesSyncService.kt)
SEEDS = [
    ("gastronomia", "restaurantes cafeterias parrillas pizzerias"),
    ("salud_farmacias", "farmacias clinicas consultorios"),
    ("ferreterias_construccion", "ferreterias corralones construccion"),
    ("supermercados_almacenes", "supermercados almacenes mercados"),
    ("automotores_talleres", "talleres mecanicos repuestos automotor"),
    ("vaca_muerta_industria", "servicios petroleros empresas industriales logistica"),
    ("servicios_profesionales", "estudios contables inmobiliarias escribanias tecnologia"),
]


class BudgetExceeded(Exception):
    pass


class AuthError(Exception):
    pass


def now_iso() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def month_key() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m")


def load_state(path: Path) -> dict:
    if path.exists():
        state = json.loads(path.read_text(encoding="utf-8"))
    else:
        state = {}
    state.setdefault("month", month_key())
    state.setdefault("requests_this_month", 0)
    state.setdefault("done", [])
    state.setdefault("places", {})
    if state["month"] != month_key():  # nuevo mes: se reinicia el contador
        state["month"] = month_key()
        state["requests_this_month"] = 0
    return state


def save_state(path: Path, state: dict) -> None:
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(json.dumps(state, ensure_ascii=False, indent=2), encoding="utf-8")
    tmp.replace(path)


class Budget:
    def __init__(self, state: dict, state_path: Path, run_cap: int, monthly_cap: int):
        self.state = state
        self.state_path = state_path
        self.run_cap = run_cap
        self.monthly_cap = monthly_cap
        self.run_used = 0

    def spend(self) -> None:
        if self.run_used >= self.run_cap:
            raise BudgetExceeded(f"tope por corrida alcanzado ({self.run_cap} requests)")
        if self.state["requests_this_month"] >= self.monthly_cap:
            raise BudgetExceeded(f"tope mensual alcanzado ({self.monthly_cap} requests)")
        self.run_used += 1
        self.state["requests_this_month"] += 1
        save_state(self.state_path, self.state)  # se persiste ANTES de llamar


def search_page(api_key: str, text_query: str, city: tuple, page_token: str | None) -> dict:
    """Una llamada a Text Search (New). Se aísla para poder testear con mocks."""
    _id, _name, _prov, lat, lng, radius = city
    body = {
        "textQuery": text_query,
        "languageCode": "es-419",
        "regionCode": "AR",
        "pageSize": 20,
        "locationBias": {
            "circle": {
                "center": {"latitude": lat, "longitude": lng},
                "radius": min(max(radius, 2000.0), 25000.0),
            }
        },
    }
    if page_token:
        body["pageToken"] = page_token
    req = urllib.request.Request(
        ENDPOINT,
        data=json.dumps(body).encode("utf-8"),
        headers={
            "Content-Type": "application/json",
            "X-Goog-Api-Key": api_key,
            "X-Goog-FieldMask": FIELD_MASK,
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))


def call_with_retry(budget: Budget, api_key: str, text_query: str, city: tuple,
                    page_token: str | None) -> dict:
    delay = 2.0
    for attempt in range(1, 4):
        budget.spend()
        try:
            return search_page(api_key, text_query, city, page_token)
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", errors="replace")
            try:
                msg = json.loads(raw).get("error", {}).get("message", "")
            except ValueError:
                msg = ""
            if e.code in (401, 403):
                raise AuthError(f"HTTP {e.code}: {msg or 'clave rechazada o API sin habilitar'}")
            if e.code in (429, 500, 502, 503, 504) and attempt < 3:
                print(f"    HTTP {e.code}, reintento {attempt}/2 en {delay:.0f}s…")
                time.sleep(delay)
                delay *= 2
                continue
            raise RuntimeError(f"HTTP {e.code}: {msg}")
        except urllib.error.URLError as e:
            if attempt < 3:
                print(f"    error de red ({e.reason}), reintento {attempt}/2 en {delay:.0f}s…")
                time.sleep(delay)
                delay *= 2
                continue
            raise
    raise RuntimeError("sin respuesta tras reintentos")


def add_places(state: dict, data: dict, city_id: str, category_id: str) -> int:
    new = 0
    for p in data.get("places", []):
        pid = (p.get("id") or "").strip()
        if not pid:
            continue
        entry = state["places"].get(pid)
        if entry is None:
            entry = {"city_ids": [], "category_ids": [], "first_seen": now_iso()}
            state["places"][pid] = entry
            new += 1
        if city_id not in entry["city_ids"]:
            entry["city_ids"].append(city_id)
        if category_id not in entry["category_ids"]:
            entry["category_ids"].append(category_id)
    return new


def export(state: dict, out_dir: Path) -> None:
    out_dir.mkdir(parents=True, exist_ok=True)
    places = state["places"]
    (out_dir / "places_ids.json").write_text(
        json.dumps(places, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    with (out_dir / "places_ids.csv").open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["place_id", "city_ids", "category_ids", "first_seen"])
        for pid, e in sorted(places.items()):
            w.writerow([pid, ";".join(e["city_ids"]), ";".join(e["category_ids"]), e["first_seen"]])


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="Recolecta place_id de Google Places con tope duro.")
    ap.add_argument("--max-requests", type=int, default=100, help="tope por corrida")
    ap.add_argument("--monthly-budget", type=int, default=1000, help="tope por mes (UTC)")
    ap.add_argument("--pages", type=int, default=2, help="páginas por (ciudad, rubro), máx 3")
    ap.add_argument("--delay", type=float, default=0.3, help="pausa entre requests (s)")
    ap.add_argument("--cities", default="", help="ids separados por coma; default: todas")
    ap.add_argument("--state", default="places_state.json")
    ap.add_argument("--out", default="out")
    ap.add_argument("--fresh", action="store_true", help="ignora los pares ya hechos")
    ap.add_argument("--dry-run", action="store_true", help="solo muestra el plan, sin llamar a la API")
    args = ap.parse_args(argv)

    args.pages = max(1, min(args.pages, 3))
    wanted = {c.strip() for c in args.cities.split(",") if c.strip()}
    cities = [c for c in CITIES if not wanted or c[0] in wanted]
    unknown = wanted - {c[0] for c in CITIES}
    if unknown:
        print(f"Ciudades desconocidas: {', '.join(sorted(unknown))}", file=sys.stderr)
        return 2

    state_path = Path(args.state)
    out_dir = Path(args.out)
    state = load_state(state_path)
    if args.fresh:
        state["done"] = []

    pending = [(c, s) for c in cities for s in SEEDS if f"{c[0]}|{s[0]}" not in state["done"]]
    worst_case = len(pending) * args.pages
    remaining_month = max(args.monthly_budget - state["requests_this_month"], 0)
    print(f"Pares (ciudad, rubro) pendientes: {len(pending)}")
    print(f"Requests en el peor caso: {worst_case} "
          f"(tope corrida {args.max_requests}; mes {state['requests_this_month']}/{args.monthly_budget}, "
          f"restan {remaining_month})")
    print(f"IDs ya guardados: {len(state['places'])}")
    if args.dry_run:
        return 0
    if not pending:
        print("Nada pendiente. Usá --fresh para repetir.")
        export(state, out_dir)
        return 0

    api_key = os.environ.get("GOOGLE_MAPS_API_KEY", "").strip()
    if not api_key:
        print("Falta la variable de entorno GOOGLE_MAPS_API_KEY.", file=sys.stderr)
        return 2

    budget = Budget(state, state_path, args.max_requests, args.monthly_budget)
    exit_code = 0
    try:
        for city, (cat_id, query) in pending:
            city_id, city_name, province = city[0], city[1], city[2]
            text_query = f"{query} en {city_name}, {province}, Argentina"
            token = None
            new_total = 0
            for page in range(args.pages):
                data = call_with_retry(budget, api_key, text_query, city, token)
                new_total += add_places(state, data, city_id, cat_id)
                token = (data.get("nextPageToken") or "").strip() or None
                save_state(state_path, state)
                if not token:
                    break
                time.sleep(args.delay)
            state["done"].append(f"{city_id}|{cat_id}")
            save_state(state_path, state)
            print(f"{city_name:<26} {cat_id:<26} +{new_total:>3} nuevos "
                  f"(total {len(state['places'])}, requests corrida {budget.run_used})")
            time.sleep(args.delay)
    except BudgetExceeded as e:
        print(f"\nCorte por tope: {e}. Reanudá más tarde; el avance quedó guardado.")
        exit_code = 3
    except AuthError as e:
        print(f"\nClave/permiso rechazado: {e}\n"
              "Revisá que Places API (New) esté habilitada y que las restricciones de la clave "
              "permitan este origen (una clave restringida a Android no sirve desde un script).",
              file=sys.stderr)
        exit_code = 4
    except KeyboardInterrupt:
        print("\nInterrumpido. El avance quedó guardado.")
        exit_code = 130
    finally:
        save_state(state_path, state)
        export(state, out_dir)
        print(f"\nExportado: {out_dir / 'places_ids.json'} y {out_dir / 'places_ids.csv'} "
              f"({len(state['places'])} place_id)")
    return exit_code


if __name__ == "__main__":
    sys.exit(main())
