"""Gera silhuetas laterais originais por carroceria, em 2 camadas:
  <tipo>_lataria.svg  -> lataria em tons de cinza (o app multiplica pela cor escolhida)
  <tipo>_detalhes.svg -> vidros, rodas, faróis, lanternas, frisos, sombra e brilho
O carro olha para a esquerda. Viewbox 1000x420, chão em y=392."""
import math, json

GROUND = 392

def rounded(points, radius):
    """Polígono com cantos arredondados (raio por vértice ou único)."""
    n = len(points); d = ""
    rs = radius if isinstance(radius, list) else [radius]*n
    for i in range(n):
        p0 = points[i-1]; p1 = points[i]; p2 = points[(i+1) % n]
        r = rs[i]
        def toward(a, b, dist):
            dx, dy = b[0]-a[0], b[1]-a[1]; L = math.hypot(dx, dy) or 1
            dist = min(dist, L/2)
            return (a[0]+dx/L*dist, a[1]+dy/L*dist)
        a = toward(p1, p0, r); b = toward(p1, p2, r)
        d += ("M" if i == 0 else "L") + f"{a[0]:.1f},{a[1]:.1f} Q{p1[0]:.1f},{p1[1]:.1f} {b[0]:.1f},{b[1]:.1f} "
    return d + "Z"

def body_path(spec):
    """Contorno da lataria: perfil de cima + parte de baixo com caixas de roda."""
    top = spec["top"]                     # de baixo-frente, subindo, até baixo-traseira
    wr = spec["wheel_r"] + 12             # raio da caixa de roda
    fx, rx = spec["front_wheel"], spec["rear_wheel"]
    wy = GROUND - spec["wheel_r"]
    bottom_y = spec["sill"]
    # Contorno superior arredondado (aberto): desenhamos como polígono fechado pelo rodapé
    pts = top + [(rx + wr + 10, bottom_y), (fx - wr - 10, bottom_y)]
    outline = rounded(pts, spec["radii"] + [6, 6])
    return outline, (fx, rx, wy, wr)

def wheel(cx, cy, r, spokes=5):
    s = [f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="#0c0d0f"/>',
         f'<circle cx="{cx}" cy="{cy}" r="{r-6}" fill="none" stroke="#24272b" stroke-width="3"/>',
         f'<circle cx="{cx}" cy="{cy}" r="{r*0.64:.1f}" fill="url(#rim)"/>']
    for k in range(spokes):
        a = math.radians(k*360/spokes - 90)
        x1, y1 = cx + math.cos(a)*r*0.14, cy + math.sin(a)*r*0.14
        x2, y2 = cx + math.cos(a)*r*0.6, cy + math.sin(a)*r*0.6
        s.append(f'<line x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}" stroke="#5b6168" stroke-width="{r*0.16:.1f}" stroke-linecap="round"/>')
    s.append(f'<circle cx="{cx}" cy="{cy}" r="{r*0.6:.1f}" fill="none" stroke="#9aa1a8" stroke-width="3"/>')
    s.append(f'<circle cx="{cx}" cy="{cy}" r="{r*0.15:.1f}" fill="#2b2f33" stroke="#aab0b6" stroke-width="2"/>')
    return "\n".join(s)

DEFS = '''<defs>
 <linearGradient id="paint" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#ffffff"/><stop offset="0.38" stop-color="#e9e9e9"/>
  <stop offset="0.55" stop-color="#bdbdbd"/><stop offset="0.8" stop-color="#9a9a9a"/>
  <stop offset="1" stop-color="#5e5e5e"/></linearGradient>
 <linearGradient id="glass" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="#2c3a44"/><stop offset="0.5" stop-color="#121a20"/>
  <stop offset="1" stop-color="#0a0f13"/></linearGradient>
 <radialGradient id="rim" cx="0.4" cy="0.35" r="0.75">
  <stop offset="0" stop-color="#e2e6ea"/><stop offset="0.6" stop-color="#8d949b"/>
  <stop offset="1" stop-color="#3a3f44"/></radialGradient>
 <radialGradient id="shadow" cx="0.5" cy="0.5" r="0.5">
  <stop offset="0" stop-color="#000" stop-opacity="0.55"/><stop offset="1" stop-color="#000" stop-opacity="0"/></radialGradient>
 <linearGradient id="shine" x1="0" y1="0" x2="1" y2="0">
  <stop offset="0" stop-color="#fff" stop-opacity="0"/><stop offset="0.5" stop-color="#fff" stop-opacity="0.55"/>
  <stop offset="1" stop-color="#fff" stop-opacity="0"/></linearGradient>
 <linearGradient id="head" x1="0" y1="0" x2="1" y2="0">
  <stop offset="0" stop-color="#fdfdf6"/><stop offset="1" stop-color="#9fb4c2"/></linearGradient>
 <linearGradient id="tail" x1="0" y1="0" x2="1" y2="0">
  <stop offset="0" stop-color="#7a0c12"/><stop offset="1" stop-color="#ff3a3f"/></linearGradient>
</defs>'''

SPECS = {
  "hatch": dict(label="Hatch compacto", wheel_r=62, front_wheel=200, rear_wheel=730, sill=348,
    top=[(64,346),(46,300),(52,256),(100,232),(300,210),(430,126),(680,120),(790,140),(846,206),(862,258),(856,326),(840,348)],
    radii=[14,22,30,60,26,40,40,46,40,26,16,10],
    glass=[(322,216),(436,136),(674,131),(770,150),(806,214)], belt=216, bpillar=[530,585],
    head=[(56,252),(112,236),(122,256),(64,270)], tail=[(832,208),(856,222),(858,258),(836,252)]),
  "seda": dict(label="Sedã", wheel_r=62, front_wheel=200, rear_wheel=770, sill=348,
    top=[(64,346),(46,300),(52,256),(100,234),(310,210),(440,128),(670,124),(790,192),(912,202),(928,250),(922,326),(904,348)],
    radii=[14,22,30,60,26,40,46,40,30,22,16,10],
    glass=[(332,216),(446,138),(666,134),(770,208)], belt=216, bpillar=[540,595],
    head=[(56,252),(112,238),(122,258),(64,270)], tail=[(902,204),(924,218),(926,252),(902,246)]),
  "suv": dict(label="SUV", wheel_r=70, front_wheel=210, rear_wheel=745, sill=318,
    top=[(58,316),(40,262),(44,214),(92,190),(300,172),(410,96),(712,90),(818,100),(864,170),(876,236),(870,300),(850,318)],
    radii=[12,22,30,60,26,40,30,30,30,24,16,10],
    glass=[(324,180),(418,106),(704,101),(800,110),(826,180)], belt=182, bpillar=[530,590],
    head=[(50,210),(106,194),(116,214),(56,228)], tail=[(846,120),(868,160),(870,216),(852,210)],
    rails=True, cladding=True),
  "picape": dict(label="Picape", wheel_r=68, front_wheel=200, rear_wheel=775, sill=326,
    top=[(60,324),(42,272),(46,222),(96,198),(306,180),(420,104),(600,100),(622,186),(932,186),(944,236),(938,306),(920,326)],
    radii=[14,22,30,60,26,36,20,8,14,20,14,10],
    glass=[(328,188),(428,114),(590,110),(600,188)], belt=190, bpillar=[505,545],
    head=[(52,218),(108,202),(118,222),(58,236)], tail=[(922,190),(942,202),(942,238),(922,234)],
    bed=True, cladding=True),
}

def svg(spec, layer):
    outline, (fx, rx, wy, wr) = body_path(spec)
    W = 1000; H = 420
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W*2}" height="{H*2}">', DEFS]
    # máscara das caixas de roda (recorta a lataria)
    cut = f'<mask id="wells"><rect width="{W}" height="{H}" fill="#fff"/>' \
          f'<circle cx="{fx}" cy="{wy}" r="{wr}" fill="#000"/><circle cx="{rx}" cy="{wy}" r="{wr}" fill="#000"/></mask>'
    out.append(f'<defs>{cut}</defs>')
    if layer == "lataria":
        out.append(f'<g mask="url(#wells)"><path d="{outline}" fill="url(#paint)"/>')
        # vinco lateral (sombra suave) e saia mais escura
        b = spec["belt"]
        out.append(f'<path d="{outline}" fill="none"/>')
        out.append(f'<rect x="0" y="{b+70}" width="{W}" height="10" fill="#000" opacity="0.10"/>')
        out.append('</g>')
    else:
        # sombra no chão
        out.append(f'<ellipse cx="{(fx+rx)/2}" cy="{GROUND+4}" rx="{(rx-fx)/2+190}" ry="16" fill="url(#shadow)"/>')
        # caixa de roda interna escura
        for x in (fx, rx):
            out.append(f'<circle cx="{x}" cy="{wy}" r="{wr}" fill="#050607"/>')
        # vidros
        gl = spec["glass"]
        gpath = rounded(gl, [10]+[22]*(len(gl)-2)+[10])
        out.append(f'<path d="{gpath}" fill="url(#glass)"/>')
        # reflexo no vidro
        x0 = gl[0][0]; x1 = gl[-1][0]
        out.append(f'<clipPath id="gc"><path d="{gpath}"/></clipPath>')
        out.append(f'<g clip-path="url(#gc)"><polygon points="{x0+60},230 {x0+150},100 {x0+215},100 {x0+125},230" fill="#fff" opacity="0.10"/>'
                   f'<polygon points="{x0+240},230 {x0+330},100 {x0+350},100 {x0+260},230" fill="#fff" opacity="0.08"/></g>')
        # coluna B
        b0, b1 = spec["bpillar"]
        out.append(f'<clipPath id="gc2"><path d="{gpath}"/></clipPath>')
        out.append(f'<rect x="{b0}" y="80" width="{b1-b0}" height="200" fill="#07090b" clip-path="url(#gc2)"/>')
        # brilho de ombro (linha de cintura)
        belt = spec["belt"]
        out.append(f'<clipPath id="bc"><path d="{outline}"/></clipPath>')
        out.append(f'<rect clip-path="url(#bc)" x="{gl[0][0]-200}" y="{belt+8}" width="{gl[-1][0]-gl[0][0]+330}" height="7" rx="3" fill="url(#shine)"/>')
        # portas
        d1 = (gl[0][0] + b0)//2 - 40
        for x in (gl[0][0]+10, b0+ (b1-b0)//2, ):
            out.append(f'<line x1="{x}" y1="{belt}" x2="{x+4}" y2="{spec["sill"]-10}" stroke="#000" stroke-opacity="0.35" stroke-width="2.5"/>')
        if not spec.get("bed"):
            x = gl[-1][0]-20
            out.append(f'<line x1="{x}" y1="{belt}" x2="{x-10}" y2="{spec["sill"]-14}" stroke="#000" stroke-opacity="0.35" stroke-width="2.5"/>')
        # maçanetas
        for x in (b0-70, (gl[-1][0]+b1)//2 - 10):
            out.append(f'<rect x="{x}" y="{belt+22}" width="38" height="8" rx="4" fill="#000" opacity="0.35"/>')
        # retrovisor
        mx, my = gl[0][0]+12, belt-6
        out.append(f'<path d="M{mx},{my} q-30,-4 -34,-22 q8,-10 34,-6 z" fill="#1a1d20"/>')
        # faróis e lanternas
        out.append(f'<polygon points="{" ".join(f"{x},{y}" for x,y in spec["head"])}" fill="url(#head)" stroke="#2a3238" stroke-width="2"/>')
        out.append(f'<polygon points="{" ".join(f"{x},{y}" for x,y in spec["tail"])}" fill="url(#tail)" stroke="#3a0a0c" stroke-width="2"/>')
        # para-choques (frisos inferiores)
        out.append(f'<rect x="{spec["top"][0][0]-10}" y="{spec["sill"]-22}" width="70" height="8" rx="4" fill="#000" opacity="0.45"/>')
        out.append(f'<rect x="{spec["top"][-1][0]-40}" y="{spec["sill"]-22}" width="60" height="8" rx="4" fill="#000" opacity="0.45"/>')
        if spec.get("cladding"):
            out.append(f'<path d="M{fx-wr-12},{spec["sill"]} A{wr+6},{wr+6} 0 0 1 {fx+wr+12},{spec["sill"]}" fill="none" stroke="#141619" stroke-width="14"/>')
            out.append(f'<path d="M{rx-wr-12},{spec["sill"]} A{wr+6},{wr+6} 0 0 1 {rx+wr+12},{spec["sill"]}" fill="none" stroke="#141619" stroke-width="14"/>')
            out.append(f'<rect x="{fx+wr+12}" y="{spec["sill"]-14}" width="{rx-fx-2*wr-24}" height="14" fill="#141619"/>')
        if spec.get("rails"):
            out.append(f'<rect x="{gl[1][0]+30}" y="{spec["top"][5][1]-12}" width="{gl[3][0]-gl[1][0]-20}" height="8" rx="4" fill="#15181b"/>')
        if spec.get("bed"):
            out.append(f'<rect x="634" y="178" width="294" height="9" rx="3" fill="#15181b"/>')
            out.append(f'<line x1="628" y1="186" x2="628" y2="{spec["sill"]-12}" stroke="#000" stroke-opacity="0.35" stroke-width="2.5"/>')
        # rodas
        out.append(wheel(fx, wy, spec["wheel_r"]))
        out.append(wheel(rx, wy, spec["wheel_r"]))
    out.append('</svg>')
    return "\n".join(out)

for k, s in SPECS.items():
    for layer in ("lataria", "detalhes"):
        open(f"{k}_{layer}.svg", "w").write(svg(s, layer))
json.dump({k: v["label"] for k, v in SPECS.items()}, open("tipos.json", "w"), ensure_ascii=False, indent=1)
print("ok")
