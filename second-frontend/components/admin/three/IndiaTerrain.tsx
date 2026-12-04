"use client";

// The dashboard's centrepiece: India in 3D, each state a block whose height and colour come from its
// orders. On load the states rise in one sweep from west to east. Drag to turn it; hover or tap a state
// for its count. Loaded only where WebGL runs and motion is welcome (DashboardHero decides).
// (ADR-0016, eighth amendment)

import { Canvas, useFrame, useThree, type ThreeEvent } from "@react-three/fiber";
import { useEffect, useMemo, useRef, useState } from "react";
import * as THREE from "three";
import { geoMercator } from "d3-geo";
import { feature } from "topojson-client";
import type { Topology, GeometryCollection } from "topojson-specification";
import type { FeatureCollection, Geometry, Position } from "geojson";
import topology from "@/lib/data/india-states.topo.json";
import type { StateOrderCount } from "@/lib/api";

interface StateProps {
  st_nm: string;
}

const SIZE = 10;
const RISE_S = 0.9;
const SWEEP_S = 1.3;
// on the dark field: a quiet raised slate for no orders, rising to the light paper for the most; orange when picked
const ZERO = new THREE.Color("#2B333C");
const LOW = new THREE.Color("#5A6675");
const HIGH = new THREE.Color("#EEF1F4");
const PICK = new THREE.Color("#FF6B1A");
const SIDE = new THREE.Color();

type StateMesh = { name: string; geometry: THREE.ExtrudeGeometry; west: number; count: number };

function buildStates(): StateMesh[] {
  const topo = topology as unknown as Topology<{ states: GeometryCollection<StateProps> }>;
  const fc = feature(topo, topo.objects.states) as FeatureCollection<Geometry, StateProps>;
  const projection = geoMercator().fitSize([SIZE, SIZE], fc);
  const pt = (p: Position) => {
    const [x, y] = projection(p as [number, number]) ?? [0, 0];
    return new THREE.Vector2(x - SIZE / 2, -(y - SIZE / 2));
  };
  const ringToPoints = (ring: Position[]) => ring.map(pt);
  return fc.features.map((f) => {
    const polygons =
      f.geometry.type === "Polygon" ? [f.geometry.coordinates] : f.geometry.type === "MultiPolygon" ? f.geometry.coordinates : [];
    const shapes = polygons.map(([outer, ...holes]) => {
      const shape = new THREE.Shape(ringToPoints(outer));
      holes.forEach((h) => shape.holes.push(new THREE.Path(ringToPoints(h))));
      return shape;
    });
    const geometry = new THREE.ExtrudeGeometry(shapes, { depth: 1, bevelEnabled: false, curveSegments: 1 });
    geometry.computeBoundingBox();
    return { name: f.properties.st_nm, geometry, west: geometry.boundingBox?.min.x ?? 0, count: 0 };
  });
}

/** Steps the camera back on narrow screens, so the whole country fits at any width. */
function FitCamera() {
  const camera = useThree((s) => s.camera);
  const size = useThree((s) => s.size);
  useEffect(() => {
    const k = Math.max(1, 1.6 / Math.max(0.3, size.width / Math.max(1, size.height)));
    camera.position.set(0, 8.2 * k, 8.6 * k);
    camera.lookAt(0, 0.1, 0.2);
    camera.updateProjectionMatrix();
  }, [camera, size]);
  return null;
}

const easeOut = (t: number) => 1 - Math.pow(1 - Math.min(1, Math.max(0, t)), 3);

function States({
  counts,
  max,
  active,
  onHover,
  onPick,
  turnRef,
}: {
  counts: Map<string, number>;
  max: number;
  active: string | null;
  onHover: (name: string | null, e?: ThreeEvent<PointerEvent>) => void;
  onPick: (name: string, e: ThreeEvent<MouseEvent>) => void;
  turnRef: React.RefObject<{ y: number; target: number; dragging: boolean }>;
}) {
  const states = useMemo(() => buildStates(), []);
  const group = useRef<THREE.Group>(null);
  const meshes = useRef<(THREE.Mesh | null)[]>([]);
  const start = useRef<number | null>(null);
  const span = useMemo(() => {
    const xs = states.map((s) => s.west);
    return { min: Math.min(...xs), max: Math.max(...xs) };
  }, [states]);

  useEffect(() => () => states.forEach((s) => s.geometry.dispose()), [states]);

  // on a log scale: one state with a thousand orders must not flatten the ones with ten
  const share = (count: number) => (count > 0 && max > 0 ? Math.log1p(count) / Math.log1p(max) : 0);
  const height = (count: number) => 0.06 + 1.7 * share(count);
  const colour = (count: number) => (count <= 0 ? ZERO : LOW.clone().lerp(HIGH, share(count)));

  useFrame((state, dt) => {
    if (start.current === null) start.current = state.clock.elapsedTime;
    const t = state.clock.elapsedTime - start.current;
    const c = turnRef.current;
    if (c && group.current) {
      // a slow sway when nobody is holding it, so the heights read as heights
      if (!c.dragging) c.target = Math.sin(t * 0.25) * 0.35;
      c.y += (c.target - c.y) * (1 - Math.exp(-4 * dt));
      group.current.rotation.y = c.y;
    }
    states.forEach((s, i) => {
      const mesh = meshes.current[i];
      if (!mesh) return;
      const count = counts.get(s.name) ?? 0;
      const delay = ((s.west - span.min) / Math.max(1e-6, span.max - span.min)) * SWEEP_S;
      mesh.scale.z = Math.max(0.001, height(count) * easeOut((t - delay) / RISE_S));
      // [top, sides]: darker sides make the heights read as heights
      const [top, side] = mesh.material as THREE.MeshStandardMaterial[];
      const want = s.name === active ? PICK : colour(count);
      const k = 1 - Math.exp(-8 * dt);
      top.color.lerp(want, k);
      side.color.lerp(SIDE.copy(want).multiplyScalar(0.55), k);
    });
  });

  return (
    <group ref={group}>
      <group rotation={[-Math.PI / 2, 0, 0]}>
        {states.map((s, i) => (
          <mesh
            key={s.name}
            ref={(m) => {
              meshes.current[i] = m;
            }}
            geometry={s.geometry}
            scale={[1, 1, 0.001]}
            onPointerOver={(e) => {
              e.stopPropagation();
              onHover(s.name, e);
            }}
            onPointerMove={(e) => onHover(s.name, e)}
            onPointerOut={() => onHover(null)}
            onClick={(e) => {
              e.stopPropagation();
              onPick(s.name, e);
            }}
          >
            <meshStandardMaterial attach="material-0" color={ZERO} roughness={0.55} metalness={0.05} />
            <meshStandardMaterial attach="material-1" color={ZERO} roughness={0.8} metalness={0} />
          </mesh>
        ))}
      </group>
    </group>
  );
}

export default function IndiaTerrain({ data }: { data: StateOrderCount[] }) {
  const wrap = useRef<HTMLDivElement>(null);
  const turn = useRef({ y: 0, target: 0, dragging: false });
  const [hover, setHover] = useState<{ name: string; x: number; y: number } | null>(null);
  const [pinned, setPinned] = useState<{ name: string; x: number; y: number } | null>(null);
  const [onScreen, setOnScreen] = useState(true);

  const counts = useMemo(() => new Map(data.map((d) => [d.state, d.orderCount])), [data]);
  const max = useMemo(() => Math.max(0, ...data.map((d) => d.orderCount)), [data]);

  useEffect(() => {
    const el = wrap.current;
    if (!el) return;
    const io = new IntersectionObserver(([entry]) => setOnScreen(entry.isIntersecting), { threshold: 0.05 });
    io.observe(el);
    return () => io.disconnect();
  }, []);

  const local = (e: { clientX: number; clientY: number }) => {
    const r = wrap.current?.getBoundingClientRect();
    return { x: e.clientX - (r?.left ?? 0), y: e.clientY - (r?.top ?? 0) };
  };

  // drag sideways to turn; a vertical swipe still scrolls the page (touch-action: pan-y)
  const onPointerDown = (e: React.PointerEvent) => {
    const c = turn.current;
    const from = { x: e.clientX, y: c.y };
    const move = (ev: PointerEvent) => {
      const dx = ev.clientX - from.x;
      if (!c.dragging && Math.abs(dx) < 5) return;
      c.dragging = true;
      c.target = from.y + dx * 0.008;
    };
    const end = () => {
      window.removeEventListener("pointermove", move);
      window.removeEventListener("pointerup", end);
      window.removeEventListener("pointercancel", end);
      setTimeout(() => (c.dragging = false), 1500);
    };
    window.addEventListener("pointermove", move);
    window.addEventListener("pointerup", end);
    window.addEventListener("pointercancel", end);
  };

  const shown = pinned ?? hover;
  const label = shown ? { ...shown, count: counts.get(shown.name) ?? 0 } : null;

  return (
    <div ref={wrap} className="terrain" onPointerDown={onPointerDown}>
      <Canvas
        dpr={[1, 2]}
        frameloop={onScreen ? "always" : "never"}
        camera={{ fov: 30, position: [0, 8.2, 8.6], near: 0.1, far: 60 }}
        gl={{ antialias: true, alpha: true }}
        onPointerMissed={() => setPinned(null)}
        style={{ touchAction: "pan-y" }}
        aria-hidden="true"
      >
        <FitCamera />
        <hemisphereLight args={["#F4F6F8", "#14171C", 1.1]} />
        <directionalLight position={[-6, 10, 4]} intensity={1.6} color="#FFFFFF" />
        <directionalLight position={[6, 3, -6]} intensity={0.5} color="#9AA7B5" />
        <States
          counts={counts}
          max={max}
          active={shown?.name ?? null}
          turnRef={turn}
          onHover={(name, e) => setHover(name && e ? { name, ...local(e.nativeEvent) } : null)}
          onPick={(name, e) => setPinned((p) => (p?.name === name ? null : { name, ...local(e.nativeEvent) }))}
        />
      </Canvas>
      {label && (
        <div className="terrain-label" style={{ left: label.x, top: label.y }} role="status">
          <b>{label.name}</b>
          <span>
            {label.count.toLocaleString("en-IN")} order{label.count === 1 ? "" : "s"}
          </span>
        </div>
      )}
    </div>
  );
}
