// Turns a STEP/IGES result from occt-import-js into coloured triangle groups.
// Returns { parts: [{ name, color: [r,g,b] | null, count }], data: Float32Array (x,y,z × 3 per triangle, all parts in order) }.
function cadToParts(result) {
  if (!result || !result.success) throw new Error("Couldn't read this CAD file");
  const groups = new Map();   // key "mesh|color" -> { name, color, chunks: [] }
  const key = (name, c) => name + "|" + (c ? c.map(v => Math.round(v * 255)).join(",") : "-");
  result.meshes.forEach((m, mi) => {
    const pos = m.attributes.position.array, idx = m.index.array;
    const name = m.name || ("Part " + (mi + 1));
    const faces = (m.brep_faces && m.brep_faces.length) ? m.brep_faces : [{ first: 0, last: idx.length / 3 - 1, color: null }];
    for (const f of faces) {
      const color = f.color || m.color || null;
      const k = key(name, color);
      let g = groups.get(k);
      if (!g) { g = { name, color, tris: [] }; groups.set(k, g); }
      for (let t = f.first; t <= f.last; t++) {
        for (let v = 0; v < 3; v++) {
          const p = idx[t * 3 + v] * 3;
          g.tris.push(pos[p], pos[p + 1], pos[p + 2]);
        }
      }
    }
  });
  const parts = []; let total = 0;
  for (const g of groups.values()) { parts.push({ name: g.name, color: g.color, count: g.tris.length / 9 }); total += g.tris.length; }
  const data = new Float32Array(total); let o = 0;
  for (const g of groups.values()) { data.set(g.tris, o); o += g.tris.length; }
  return { parts, data };
}
if (typeof module !== "undefined") module.exports = { cadToParts };
