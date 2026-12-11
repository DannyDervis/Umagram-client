# Генерирует 4 темы Umagramm (.attheme) из макета: база day/night + дефолты Telegram, перекраска акцента и нейтралей
import re, colorsys, sys, os
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
M = ROOT + '/TMessagesProj/src/main'
src = open(M + '/java/org/telegram/ui/ActionBar/ThemeColors.java', encoding='utf-8').read()
names = dict(re.findall(r'colorKeysMap\.put\((key_\w+),\s*"(\w+)"\)', src))
defaults = {}
for k, v in re.findall(r'defaultColors\[(key_\w+)\]\s*=\s*(0x[0-9a-fA-F]+)\s*;', src):
    if k in names: defaults[names[k]] = int(v, 16) & 0xffffffff

def load(fn):
    d = {}
    for line in open(M + '/assets/' + fn, encoding='utf-8', errors='ignore'):
        if line.startswith('WPS'): break
        m = re.match(r'^(\w+)=(-?\d+)\s*$', line)
        if m: d[m.group(1)] = int(m.group(2)) & 0xffffffff
    return d

def hx(s):
    s = s.lstrip('#'); return 0xff000000 | int(s, 16)
def rgba(r, g, b, a): return (int(a*255+.5) << 24) | (int(r) << 16) | (int(g) << 8) | int(b)
def split(c): return (c >> 16) & 255, (c >> 8) & 255, c & 255, (c >> 24) & 255
def hls(c):
    r, g, b, a = split(c); h, l, s = colorsys.rgb_to_hls(r/255, g/255, b/255); return h*360, l, s, a
def from_hls(h, l, s, a):
    r, g, b = colorsys.hls_to_rgb((h % 360)/360, max(0, min(1, l)), max(0, min(1, s)))
    return (a << 24) | (round(r*255) << 16) | (round(g*255) << 8) | round(b*255)
def lum(c): return hls(c)[1]
def mix(c1, c2, t):
    a = split(c1); b = split(c2)
    return (round(a[3]+(b[3]-a[3])*t) << 24) | (round(a[0]+(b[0]-a[0])*t) << 16) | (round(a[1]+(b[1]-a[1])*t) << 8) | round(a[2]+(b[2]-a[2])*t)
def alpha(c, a): return (c & 0xffffff) | (int(a*255+.5) << 24)

T = {
 'uma_white': dict(dark=False, text='5A3A20', sub='9C8672', acc='5FB30A', page='EEECF3', panel='E9E6EF', k1='FFFFFF', k2='F6F4F9', bar='FFFFFF',
   p1='A0E003', p2='64BD09', ptext='FFFFFF', s1='FEFCFD', s2='E4E2E7', out1='E8F9CB', outText='4A3018', outSub='6F9A3A', wall='EDEFE5', inb='FFFFFF',
   ramp=['24160A', '5A3A20', '9C8672', 'C9BFC9', 'E9E6EF', 'F6F4F9', 'FFFFFF']),
 'uma_dark': dict(dark=True, text='F3E3CC', sub='A8957F', acc='93D51A', page='1C1714', panel='161210', k1='2E2621', k2='28211D', bar='362D27',
   p1='8ED308', p2='56A206', ptext='FFFFFF', s1='4C4038', s2='3A302A', out1='3E5A1C', outText='F4F0DC', outSub='A9C77A', wall='1E1814', inb='2E2621',
   ramp=['0C0907', '161210', '1C1714', '28211D', '362D27', '4C4038', '7A6A5C', 'A8957F', 'F3E3CC', 'FFF8EE']),
 'classic_white': dict(dark=False, text='1C1C1E', sub='8A8A8F', acc='3A3A3E', page='EFEFF2', panel='E8E8EC', k1='FFFFFF', k2='F7F7F9', bar='FFFFFF',
   p1='505055', p2='2B2B2E', ptext='FFFFFF', s1='FFFFFF', s2='E8E8EB', out1='E4E4E8', outText='1C1C1E', outSub='76767C', wall='ECECEF', inb='FFFFFF',
   ramp=['000000', '1C1C1E', '8A8A8F', 'C7C7CC', 'E8E8EC', 'F7F7F9', 'FFFFFF']),
 'classic_dark': dict(dark=True, text='EDEDEF', sub='8E8E94', acc='E6E6E9', page='141416', panel='101012', k1='222225', k2='1D1D20', bar='2A2A2E',
   p1='FFFFFF', p2='D2D2D6', ptext='1C1C1E', s1='37373B', s2='2B2B2E', out1='3A3A3F', outText='EDEDEF', outSub='9A9AA0', wall='151517', inb='222225',
   ramp=['000000', '101012', '141416', '1D1D20', '2A2A2E', '37373B', '5E5E64', '8E8E94', 'EDEDEF', 'FFFFFF']),
}

def ramp_map(stops, l, a):
    st = sorted((lum(c), c) for c in stops)
    if l <= st[0][0]: return alpha(st[0][1], a/255)
    for (l0, c0), (l1, c1) in zip(st, st[1:]):
        if l <= l1:
            return alpha(mix(c0, c1, (l-l0)/max(1e-6, l1-l0)), a/255)
    return alpha(st[-1][1], a/255)

SKIP = ('avatar_', 'calls_', 'voipgroup_', 'premium', 'stories_', 'code_', 'statisticChartLine', 'chat_attach', 'profile_verified', 'chats_verified')
def recolor(key, c, t):
    if key.startswith(SKIP) or key.endswith(('Red', 'Green', 'Orange', 'Violet', 'Cyan', 'Pink', 'Purple')): return c
    h, l, s, a = hls(c)
    acc = hx(t['acc']); ah, al, as_, _ = hls(acc)
    if s > 0.22 and 185 <= h <= 240 and 0.12 < l < 0.97:   # синий акцент Telegram
        base_l = 0.56
        d = al - base_l
        w = max(0, 1 - abs(l - base_l) / 0.45)
        nl = l + d * w
        if as_ < 0.05:   # классика — серый
            return from_hls(0, nl, 0, a)
        return from_hls(ah, nl, min(1, as_ * min(1.2, s / 0.8)), a)
    if s < 0.16:   # нейтраль
        return ramp_map([hx(x) for x in t['ramp']], l, a)
    return c

def build(name, t):
    base = dict(defaults); base.update(load('night.attheme' if t['dark'] else 'day.attheme'))
    out = {k: recolor(k, v, t) for k, v in base.items()}
    H = lambda x: hx(t[x])
    sep = alpha(H('text'), .10 if not t['dark'] else .14)
    ov = {
      'windowBackgroundWhite': H('k1'), 'windowBackgroundGray': H('page'), 'windowBackgroundGrayShadow': alpha(0, .12),
      'actionBarDefault': H('bar'), 'actionBarDefaultTitle': H('text'), 'actionBarDefaultIcon': H('text'), 'actionBarDefaultSubtitle': H('sub'),
      'actionBarDefaultSelector': alpha(H('acc'), .15), 'actionBarActionModeDefault': H('bar'), 'actionBarActionModeDefaultIcon': H('text'),
      'actionBarDefaultSearch': H('text'), 'actionBarDefaultSearchPlaceholder': H('sub'),
      'actionBarTabActiveText': H('ptext'), 'actionBarTabUnactiveText': H('sub'), 'actionBarTabLine': H('acc'), 'actionBarTabSelector': alpha(H('acc'), .15),
      'telegram_color_dialogsLogo': H('text'),
      'windowBackgroundWhiteBlackText': H('text'), 'windowBackgroundWhiteGrayText': H('sub'), 'windowBackgroundWhiteGrayText2': H('sub'),
      'windowBackgroundWhiteGrayText3': H('sub'), 'windowBackgroundWhiteGrayText4': H('sub'), 'windowBackgroundWhiteHintText': H('sub'),
      'windowBackgroundWhiteValueText': H('acc'), 'windowBackgroundWhiteBlueHeader': H('acc'), 'windowBackgroundWhiteBlueText': H('acc'),
      'windowBackgroundWhiteBlueText4': H('acc'), 'windowBackgroundWhiteLinkText': H('acc'), 'windowBackgroundWhiteBlueButton': H('acc'),
      'windowBackgroundWhiteBlueIcon': H('acc'), 'windowBackgroundChecked': H('p2'), 'windowBackgroundCheckText': H('ptext'),
      'switchTrackChecked': H('p2'), 'switchTrack': H('s2'), 'switch2TrackChecked': H('p2'), 'checkbox': H('p2'), 'checkboxCheck': H('ptext'),
      'checkboxSquareBackground': H('p2'), 'checkboxSquareCheck': H('ptext'), 'radioBackgroundChecked': H('p2'),
      'divider': sep, 'chats_menuBackground': H('k1'), 'chats_menuItemText': H('text'), 'chats_menuItemIcon': H('sub'),
      'chats_name': H('text'), 'chats_secretName': H('acc'), 'chats_message': H('sub'), 'chats_message_threeLines': H('sub'),
      'chats_nameMessage': H('text'), 'chats_nameMessage_threeLines': H('text'), 'chats_date': H('sub'), 'chats_actionMessage': H('acc'),
      'chats_attachMessage': H('acc'), 'chats_draft': 0xffDD4B39, 'chats_pinnedIcon': H('sub'), 'chats_muteIcon': H('sub'),
      'chats_unreadCounter': H('p2'), 'chats_unreadCounterText': H('ptext'), 'chats_unreadCounterMuted': H('s2'),
      'chats_sentCheck': H('acc'), 'chats_sentReadCheck': H('acc'), 'chats_sentClock': H('sub'),
      'chats_pinnedOverlay': alpha(H('acc'), .07 if not t['dark'] else .06),
      'chats_actionBackground': H('p2'), 'chats_actionPressedBackground': H('p1'), 'chats_actionIcon': H('ptext'),
      'chats_onlineCircle': 0xff4BCB1C if 'uma' in name else H('acc'),
      'chats_tabletSelectedOverlay': alpha(H('acc'), .1), 'listSelectorSDK21': alpha(H('text'), .07),
      'featuredStickers_addButton': H('p2'), 'featuredStickers_addButtonPressed': H('p1'), 'featuredStickers_buttonText': H('ptext'),
      'chat_wallpaper': H('wall'), 'chat_inBubble': H('inb'), 'chat_inBubbleSelected': mix(H('inb'), H('acc'), .12),
      'chat_outBubble': H('out1'), 'chat_outBubbleSelected': mix(H('out1'), H('acc'), .15),
      'chat_messageTextIn': H('text'), 'chat_messageTextOut': H('outText'), 'chat_inTimeText': H('sub'), 'chat_outTimeText': H('outSub'),
      'chat_outSentCheck': H('outSub'), 'chat_outSentCheckRead': H('outSub'), 'chat_outSentClock': H('outSub'),
      'chat_messageLinkIn': H('acc'), 'chat_messageLinkOut': H('outSub'), 'chat_inReplyLine': H('acc'), 'chat_outReplyLine': H('outSub'),
      'chat_inReplyNameText': H('acc'), 'chat_outReplyNameText': H('outSub'), 'chat_messagePanelBackground': H('bar'),
      'chat_messagePanelText': H('text'), 'chat_messagePanelHint': H('sub'), 'chat_messagePanelIcons': H('sub'), 'chat_messagePanelSend': H('acc'),
      'chat_messagePanelVoiceBackground': H('p2'), 'chat_recordedVoiceBackground': H('p2'), 'chat_goDownButton': H('k1'), 'chat_goDownButtonIcon': H('sub'),
      'chat_serviceBackground': H('k1'), 'chat_serviceText': H('sub'), 'chat_serviceLink': H('acc'), 'chat_serviceIcon': H('sub'),
      'dialogBackground': H('k1'), 'dialogTextBlack': H('text'), 'dialogTextGray': H('sub'), 'dialogTextGray2': H('sub'), 'dialogTextGray3': H('sub'),
      'dialogButton': H('acc'), 'dialogTextBlue': H('acc'), 'dialogTextLink': H('acc'), 'dialogCheckboxSquareBackground': H('p2'),
      'dialogRoundCheckBox': H('p2'), 'dialogRadioBackgroundChecked': H('p2'), 'dialogLineProgress': H('acc'),
      'dialogFloatingButton': H('p2'), 'dialogFloatingIcon': H('ptext'),
      'actionBarDefaultSubmenuBackground': H('k1'), 'actionBarDefaultSubmenuItem': H('text'), 'actionBarDefaultSubmenuItemIcon': H('sub'),
      'graySection': H('page'), 'graySectionText': H('sub'), 'key_graySectionText': H('sub'),
      'glass_targetMainTabs': H('k1'), 'glass_tabSelected': H('ptext'), 'glass_tabSelectedText': H('ptext'), 'glass_tabUnselected': H('sub'),
      'profile_actionBackground': H('p2'), 'profile_actionIcon': H('ptext'), 'profile_title': H('text'), 'profile_tabSelectedLine': H('acc'),
      'profile_tabSelectedText': H('acc'), 'player_progress': H('acc'), 'player_button': H('text'), 'inappPlayerPlayPause': H('acc'),
      'progressCircle': H('acc'), 'undo_background': H('k1'), 'undo_infoColor': H('text'), 'undo_cancelColor': H('acc'),
      'profile_tabText': H('sub'), 'profile_tabSelector': alpha(H('acc'), .12),
    }
    for k, v in ov.items():
        if k in out or k in defaults: out[k] = v
    path = M + '/assets/' + name + '.attheme'
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        for k in sorted(out):
            v = out[k]; v = v - (1 << 32) if v & 0x80000000 else v
            f.write(f'{k}={v}\n')
    print(name, len(out), 'keys')

for n, t in T.items(): build(n, t)
