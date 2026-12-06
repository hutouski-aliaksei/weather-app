"""Generates glass-style animated vector drawables for the widget prototype (stage 2.4)."""
import sys, os

OUT = sys.argv[1]
AAPT = 'xmlns:aapt="http://schemas.android.com/aapt"'
ANDROID = 'xmlns:android="http://schemas.android.com/apk/res/android"'

def ell(cx, cy, rx, ry):
    return f"M{cx - rx:.2f},{cy} a{rx},{ry} 0 1,0 {2 * rx},0 a{rx},{ry} 0 1,0 {-2 * rx},0 z"


def radial(cx, cy, r, stops):
    items = ''.join(f'<item android:offset="{o}" android:color="{c}"/>' for o, c in stops)
    return (f'<aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="{cx:.2f}" '
            f'android:centerY="{cy:.2f}" android:gradientRadius="{r:.2f}">{items}</gradient></aapt:attr>')


def linear(x1, y1, x2, y2, stops, attr='fillColor'):
    items = ''.join(f'<item android:offset="{o}" android:color="{c}"/>' for o, c in stops)
    return (f'<aapt:attr name="android:{attr}"><gradient android:type="linear" android:startX="{x1}" android:startY="{y1}" '
            f'android:endX="{x2}" android:endY="{y2}">{items}</gradient></aapt:attr>')


# One cumulus silhouette (flat-ish base, billowed top). Volume comes from soft clipped
# shading blobs with transparent edges, so no individual "balls" are visible.
CUMULUS = ("M12,46 C6,46 4,40 8,36.5 C6,30 12,25.5 18,27.5 C19,20 27,16 33,19 C36,12 47,12 50,20 "
           "C56,19 61,25 58,31 C62,34 61,41 56,42.5 C56,45 54,46 51,46 C40,47.5 22,47.5 12,46 Z")
LIGHT = [(0, '#FFFFFFFF'), (0.4, '#FFF4F7FB'), (0.75, '#FFD6DEEA'), (1, '#FFAAB7CC')]
DARK = [(0, '#FFE2E7F0'), (0.4, '#FFB5BFD1'), (0.75, '#FF8491AA'), (1, '#FF5E6A84')]
BACK = [(0, '#FFEEF2F8'), (0.6, '#FFC6CFDE'), (1, '#FF9DA9C1')]
SHADOWS = [(28, 31, 10), (45, 28, 8), (20, 39, 7), (40, 41, 10), (52, 37, 6)]
LIGHTS = [(41, 17, 9), (27, 22, 7.5), (15, 32, 5.5), (55, 26, 5.5)]


def cloud(stops, name, dark=False):
    shade = '#2E34405F' if not dark else '#4026304A'
    out = [f'<group android:name="{name}">',
           f'<path android:pathData="{CUMULUS}">{radial(28, 16, 40, stops)}</path>',
           '<group>', f'<clip-path android:pathData="{CUMULUS}"/>']
    for cx, cy, r in SHADOWS:
        out.append(f'<path android:pathData="{ell(cx, cy, r, r * 0.8)}">{radial(cx, cy, r, [(0, shade), (1, shade[:1] + "00" + shade[3:])])}</path>')
    out.append(f'<path android:pathData="{CUMULUS}">{linear(0, 30, 0, 48, [(0, "#0034405F"), (1, "#8034405F")])}</path>')
    hl = '#E6FFFFFF' if not dark else '#80FFFFFF'
    for cx, cy, r in LIGHTS:
        out.append(f'<path android:pathData="{ell(cx, cy, r, r * 0.75)}">{radial(cx, cy, r, [(0, hl), (1, "#00FFFFFF")])}</path>')
    out += ['</group>', '</group>']
    return out


DROP = "M0,-7 C2.7,-3.3 4.2,-0.8 4.2,1.8 A4.2,4.2 0 0,1 -4.2,1.8 C-4.2,-0.8 -2.7,-3.3 0,-7 Z"


def drop(name, x, y, s):
    return [
        f'<group android:translateX="{x}" android:translateY="{y}" android:scaleX="{s}" android:scaleY="{s}">',
        f'<group android:name="{name}">',
        f'<path android:name="{name}_t" android:pathData="M-0.6,-15 h1.2 v8.5 h-1.2 z">{linear(0, -15, 0, -6.5, [(0, "#00D6ECFF"), (1, "#8CD6ECFF")])}</path>',
        f'<path android:name="{name}_b" android:pathData="{DROP}">{linear(-2.5, -7, 2.5, 6, [(0, "#F2EEF8FF"), (0.45, "#C78CC8FF"), (1, "#EB1F5FE0")])}</path>',
        f'<path android:name="{name}_r" android:pathData="{DROP}" android:strokeColor="#660E3A9A" android:strokeWidth="0.5"/>',
        f'<path android:name="{name}_c" android:pathData="{ell(0.7, 2.7, 2.3, 1.4)}" android:fillColor="#99E2F4FF"/>',
        f'<path android:name="{name}_h" android:pathData="M-2.4,1.3 C-2.7,-1 -1.3,-3.4 -0.2,-4.7" android:strokeColor="#F2FFFFFF" android:strokeWidth="1" android:strokeLineCap="round"/>',
        '</group></group>']


def kf_anim(target_prop, dur, frames, delay=0, kind='floatType'):
    kfs = ''.join(f'<keyframe android:fraction="{f}" android:value="{v}"/>' for f, v in frames)
    return (f'<objectAnimator android:duration="{dur}" android:startOffset="{delay}" android:repeatCount="infinite">'
            f'<propertyValuesHolder android:propertyName="{target_prop}" android:valueType="{kind}">{kfs}</propertyValuesHolder>'
            f'</objectAnimator>')


def target(name, anims):
    return f'<target android:name="{name}"><aapt:attr name="android:animation"><set>{"".join(anims)}</set></aapt:attr></target>'


def bob():
    return ('<objectAnimator android:propertyName="translateY" android:duration="3200" android:valueFrom="-1" android:valueTo="1" '
            'android:repeatCount="infinite" android:repeatMode="reverse" android:interpolator="@android:anim/accelerate_decelerate_interpolator"/>')


def drop_targets(name, delay):
    fall = kf_anim('translateY', 1500, [(0, -5), (1, 8)], delay)
    fade = [(0, 0), (0.2, 1), (0.8, 1), (1, 0)]
    out = [target(name, [fall])]
    for part, prop in (('t', 'fillAlpha'), ('b', 'fillAlpha'), ('c', 'fillAlpha'), ('r', 'strokeAlpha'), ('h', 'strokeAlpha')):
        out.append(target(f'{name}_{part}', [kf_anim(prop, 1500, fade, delay)]))
    return out


def avd(name, vector_body, targets):
    xml = (f'<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by gen_avd.py (stage 2.4 widget prototype). -->\n'
           f'<animated-vector {ANDROID} {AAPT}>\n<aapt:attr name="android:drawable">\n'
           f'<vector android:width="64dp" android:height="64dp" android:viewportWidth="64" android:viewportHeight="64">\n'
           + '\n'.join(vector_body) + '\n</vector>\n</aapt:attr>\n' + '\n'.join(targets) + '\n</animated-vector>\n')
    with open(os.path.join(OUT, name + '.xml'), 'w', encoding='utf-8') as f:
        f.write(xml)


# --- glass rain ---------------------------------------------------------------
body = ['<group android:translateY="-6">'] + cloud(LIGHT, 'cloud') + ['</group>']
for i, (x, y) in enumerate([(20, 51), (32, 55), (44, 51)]):
    body += drop(f'd{i}', x, y, 0.85)
targets = [target('cloud', [bob()])]
for i, delay in enumerate([0, 500, 1000]):
    targets += drop_targets(f'd{i}', delay)
avd('avd_glass_rain', body, targets)

# --- glass thunder ------------------------------------------------------------
BOLT = "M35,37 L31.8,43 L34.6,44 L30.2,51 L32.8,51.8 L28,60 M31.8,43 L27.6,46.4 L28.2,49 M30.2,51 L35.4,55.4 L35,58"
STRIKE = [(0, 0), (0.63, 0), (0.64, 1), (0.655, 0.1), (0.67, 1), (0.685, 0.35), (0.70, 0.95), (0.76, 0), (1, 0)]
body = ['<group android:translateX="30" android:translateY="4" android:scaleX="0.56" android:scaleY="0.56">'] + cloud(BACK, 'back') + ['</group>']
body += ['<group android:translateY="-8">'] + cloud(DARK, 'cloud', dark=True)
body += [f'<path android:name="glow" android:pathData="{ell(33, 36, 19, 9)}">{radial(33, 36, 19, [(0, "#F2FFFFFF"), (0.5, "#99CFE0FF"), (1, "#00CFE0FF")])}</path>', '</group>']
body += [f'<path android:name="b1" android:pathData="{BOLT}" android:strokeColor="#739FC2FF" android:strokeWidth="5" android:strokeLineCap="round" android:strokeLineJoin="round"/>',
         f'<path android:name="b2" android:pathData="{BOLT}" android:strokeColor="#FFE6EFFF" android:strokeWidth="2.2" android:strokeLineCap="round" android:strokeLineJoin="round"/>',
         f'<path android:name="b3" android:pathData="{BOLT}" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.1" android:strokeLineCap="round" android:strokeLineJoin="round"/>']
for i, (x, y) in enumerate([(18, 50), (47, 51)]):
    body += drop(f'd{i}', x, y, 0.75)
targets = [target('cloud', [bob()]), target('glow', [kf_anim('fillAlpha', 4200, STRIKE)])]
for b in ('b1', 'b2', 'b3'):
    targets.append(target(b, [kf_anim('strokeAlpha', 4200, STRIKE)]))
for i, delay in enumerate([0, 600]):
    targets += drop_targets(f'd{i}', delay)
avd('avd_glass_thunder', body, targets)
print('ok')
