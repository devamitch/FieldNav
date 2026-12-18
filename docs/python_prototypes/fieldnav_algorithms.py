"""
FieldNav Mini — Python Algorithm Prototype (Pre-Android Algorithm Sandbox)
========================================================================
Why this file exists:
In agricultural navigation engineering (such as FieldBee), senior developers prototype
geospatial math and graph routing in Python first because Python lets you test equations
in seconds before porting them into high-speed native Kotlin on Android.

Run locally with:
    python3 docs/python_prototypes/fieldnav_algorithms.py
"""

from __future__ import annotations
from dataclasses import dataclass
import heapq
import math
from typing import Dict, List, Optional, Tuple

EARTH_RADIUS_METERS = 6_378_137.0


@dataclass(frozen=True)
class GeoPoint:
    """GPS coordinate in WGS84 degrees (latitude = North/South, longitude = East/West)."""
    latitude: float
    longitude: float


@dataclass(frozen=True)
class MetricPoint:
    """Flat local metre coordinate relative to a field's center point."""
    east_m: float
    north_m: float


def to_metric(point: GeoPoint, origin: GeoPoint) -> MetricPoint:
    """Converts spherical GPS degrees into flat X/Y metres for exact row spacing math."""
    origin_lat_rad = math.radians(origin.latitude)
    d_lon_rad = math.radians(point.longitude - origin.longitude)
    d_lat_rad = math.radians(point.latitude - origin.latitude)
    east_m = d_lon_rad * EARTH_RADIUS_METERS * math.cos(origin_lat_rad)
    north_m = d_lat_rad * EARTH_RADIUS_METERS
    return MetricPoint(east_m=east_m, north_m=north_m)


def to_geo(metric: MetricPoint, origin: GeoPoint) -> GeoPoint:
    """Converts flat metres back into GPS degrees so MapLibre can draw the result."""
    cos_lat = max(math.cos(math.radians(origin.latitude)), 1e-6)
    d_lat_deg = math.degrees(metric.north_m / EARTH_RADIUS_METERS)
    d_lon_deg = math.degrees(metric.east_m / (EARTH_RADIUS_METERS * cos_lat))
    return GeoPoint(latitude=origin.latitude + d_lat_deg, longitude=origin.longitude + d_lon_deg)


def haversine_distance_m(a: GeoPoint, b: GeoPoint) -> float:
    """Computes great-circle distance in metres between two GPS coordinates."""
    d_lat = math.radians(b.latitude - a.latitude)
    d_lon = math.radians(b.longitude - a.longitude)
    lat1, lat2 = math.radians(a.latitude), math.radians(b.latitude)
    h = math.sin(d_lat / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin(d_lon / 2) ** 2
    return 2.0 * EARTH_RADIUS_METERS * math.atan2(math.sqrt(h), math.sqrt(max(0.0, 1.0 - h)))


def dijkstra_or_astar(
    nodes: Dict[str, GeoPoint],
    edges: List[Tuple[str, str, float]],
    start_id: str,
    goal_id: str,
    use_astar: bool = True,
) -> Tuple[List[str], float, int]:
    """
    Prototype of weighted road/headland routing.
    - Dijkstra: heuristic h(n) = 0
    - A*: heuristic h(n) = straight-line metre distance to goal
    Returns: (best_path_ids, total_cost, nodes_explored)
    """
    adj: Dict[str, List[Tuple[str, float]]] = {nid: [] for nid in nodes}
    for u, v, w in edges:
        adj[u].append((v, w))
        adj[v].append((u, w))

    def heuristic(nid: str) -> float:
        return haversine_distance_m(nodes[nid], nodes[goal_id]) if use_astar else 0.0

    g_score: Dict[str, float] = {nid: float("inf") for nid in nodes}
    g_score[start_id] = 0.0
    prev: Dict[str, str] = {}
    closed = set()
    heap: List[Tuple[float, float, str]] = [(heuristic(start_id), 0.0, start_id)]
    explored = 0

    while heap:
        _, g_cur, cur = heapq.heappop(heap)
        if cur in closed:
            continue
        closed.add(cur)
        explored += 1
        if cur == goal_id:
            break
        for nxt, weight in adj[cur]:
            if nxt in closed:
                continue
            cand = g_cur + weight
            if cand < g_score[nxt]:
                g_score[nxt] = cand
                prev[nxt] = cur
                heapq.heappush(heap, (cand + heuristic(nxt), cand, nxt))

    path: List[str] = []
    cur: Optional[str] = goal_id
    while cur is not None:
        path.append(cur)
        cur = prev.get(cur)
    path.reverse()
    return path, g_score[goal_id], explored


if __name__ == "__main__":
    sample_nodes = {
        "gate": GeoPoint(13.1393, 77.5989),
        "pump": GeoPoint(13.1394, 77.5999),
        "culvert": GeoPoint(13.1401, 77.5999),
        "depot": GeoPoint(13.1408, 77.6010),
    }
    sample_edges = [
        ("gate", "pump", 110.0),
        ("pump", "culvert", 95.0),
        ("culvert", "depot", 140.0),
        ("pump", "depot", 290.0),
    ]
    d_res = dijkstra_or_astar(sample_nodes, sample_edges, "gate", "depot", use_astar=False)
    a_res = dijkstra_or_astar(sample_nodes, sample_edges, "gate", "depot", use_astar=True)
    print("Dijkstra:", d_res)
    print("A*:      ", a_res)
