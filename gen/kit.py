"""Drawing kit for the chat-style script book: fonts, emoji, bubbles, cards."""
import os, re, html, hashlib
from reportlab.lib import colors
from reportlab.lib.styles import ParagraphStyle
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import Flowable, Paragraph, Table, TableStyle

HERE = os.path.dirname(os.path.abspath(__file__))
EMO_DIR = os.path.join(HERE, '..', 'fonts')
DJ = '/usr/share/fonts/truetype/dejavu/'
for name, f in [('Sans', 'DejaVuSans.ttf'), ('Sans-B', 'DejaVuSans-Bold.ttf'),
                ('Sans-I', 'DejaVuSans-Oblique.ttf'), ('Serif', 'DejaVuSerif.ttf'),
                ('Serif-B', 'DejaVuSerif-Bold.ttf'), ('Serif-I', 'DejaVuSerif-Italic.ttf')]:
    pdfmetrics.registerFont(TTFont(name, DJ + f))
pdfmetrics.registerFontFamily('Sans', normal='Sans', bold='Sans-B', italic='Sans-I', boldItalic='Sans-B')
pdfmetrics.registerFontFamily('Serif', normal='Serif', bold='Serif-B', italic='Serif-I', boldItalic='Serif-B')

W, H = 396, 704                      # one phone screen, 9:16
INK, MUTED = colors.HexColor('#1F2933'), colors.HexColor('#6B7785')
C = {k: colors.HexColor(v) for k, v in {
    'them': '#FFFFFF', 'me': '#DDF7C8', 'old': '#F4EAD3', 'line': '#D5DBE1', 'pill': '#E6EBF0',
    'bar': '#0F4C5C', 'bar_old': '#7A5C2E', 'bar_grp': '#3D405B', 'bar_unk': '#111111',
    'pin': '#FFF4CC', 'pin_l': '#D9A520', 'ch': '#EDF2FF', 'ch_l': '#6C8BE0',
    'kh': '#F6EFE0', 'kh_l': '#9C7A3C', 'note': '#F3EFFA', 'note_l': '#8E6BBF',
    'br': '#5B3F8C', 'dark': '#1F2933', 'right': '#1E8E5A', 'wrong': '#C0392B', 'part': '#C77700',
    'paper': '#F7F8FA'}.items()}
NAMES = ['#B03A2E', '#1F618D', '#117A65', '#7D3C98', '#AF601A', '#2E4053', '#C2185B', '#00796B']

_EMO = {}


def emoji_png(ch):
    """Rasterise one colour emoji once; return its path."""
    if ch not in _EMO:
        from PIL import Image, ImageDraw, ImageFont
        os.makedirs(EMO_DIR, exist_ok=True)
        p = os.path.join(EMO_DIR, 'e_%x.png' % ord(ch))
        if not os.path.exists(p):
            font = ImageFont.truetype('/usr/share/fonts/truetype/noto/NotoColorEmoji.ttf', 109)
            im = Image.new('RGBA', (136, 128), (0, 0, 0, 0))
            ImageDraw.Draw(im).text((0, 0), ch, font=font, embedded_color=True)
            im = im.crop(im.getbbox()).resize((56, 56), Image.LANCZOS)
            im.save(p)
        _EMO[ch] = p
    return _EMO[ch]


def rich(text, size=10.2):
    """Escape for Paragraph and swap emoji for inline images."""
    out = html.escape(text, quote=False)
    def sub(m):
        return '<img src="%s" width="%.1f" height="%.1f" valign="-2"/>' % (emoji_png(m.group(0)), size + 1.5, size + 1.5)
    return re.sub('[\U0001F000-\U0001FAFF]', sub, out)


def st(name, font='Sans', size=9.4, lead=None, color=INK, **kw):
    return ParagraphStyle(name, fontName=font, fontSize=size, leading=lead or size * 1.36,
                          textColor=color, **kw)


S = {
    'msg': st('msg', size=10.2), 'small': st('small', size=7.6, color=MUTED), 'card': st('card', size=9.4),
    'cardb': st('cardb', font='Sans-B', size=9.4), 'tag': st('tag', font='Sans-B', size=6.8, color=MUTED),
    'note': st('note', font='Sans-I', size=8.6, color=colors.HexColor('#5B4B7A')),
    'white': st('white', size=9.6, color=colors.white), 'whiteb': st('whiteb', font='Sans-B', size=10.2, color=colors.white),
    'h1': st('h1', font='Serif-B', size=22, lead=26), 'h2': st('h2', font='Serif-B', size=13.5, lead=17, spaceBefore=10, spaceAfter=4),
    'body': st('body', font='Serif', size=10, lead=14.6, spaceAfter=5),
    'quote': st('quote', font='Serif-I', size=11.5, lead=16, color=colors.HexColor('#0F4C5C'), leftIndent=8, spaceBefore=4, spaceAfter=8),
    'bul': st('bul', font='Serif', size=9.8, lead=14, leftIndent=12, bulletIndent=2, spaceAfter=3),
}


def name_color(who):
    return colors.HexColor(NAMES[int(hashlib.md5(who.encode()).hexdigest(), 16) % len(NAMES)])


class Bubble(Flowable):
    """One chat message. side: 'L' or 'R'. kind: them / me / old."""
    PX, PY = 8, 5

    def __init__(self, who, text, time, side='L', kind='them', show_name=True):
        super().__init__()
        self.who, self.time, self.side, self.kind = who, time, side, kind
        self.show_name = show_name and side == 'L'
        self.p = Paragraph(rich(text), S['msg'])

    def wrap(self, aw, ah):
        self.aw = aw
        inner = aw * 0.80 - 2 * self.PX
        _, h = self.p.wrap(inner, ah)
        lw = max(self.p.getActualLineWidths0() or [0])
        nw = pdfmetrics.stringWidth(self.who, 'Sans-B', 7.4) if self.show_name else 0
        tw = pdfmetrics.stringWidth(self.time, 'Sans', 6.4)
        self.bw = min(max(lw, nw, tw + 6) + 2 * self.PX + 2, aw * 0.80)
        self.th = h
        self.bh = h + 2 * self.PY + 8 + (10 if self.show_name else 0)
        return aw, self.bh + (5 if self.show_name else 3)

    def draw(self):
        c = self.canv
        x = 0 if self.side == 'L' else self.aw - self.bw
        c.setFillColor(C[self.kind]); c.setStrokeColor(C['line']); c.setLineWidth(0.6)
        c.roundRect(x, 0, self.bw, self.bh, 7, fill=1, stroke=1)
        y = self.bh - self.PY
        if self.show_name:
            c.setFont('Sans-B', 7.4); c.setFillColor(name_color(self.who))
            c.drawString(x + self.PX, y - 7.4, self.who); y -= 10
        self.p.drawOn(c, x + self.PX, y - self.th)
        c.setFont('Sans', 6.4); c.setFillColor(MUTED)
        c.drawRightString(x + self.bw - self.PX, self.PY - 1, self.time)


class Pill(Flowable):
    """A centred grey system line: typing, last seen, deleted."""
    def __init__(self, text):
        super().__init__()
        self.p = Paragraph(rich(text, 7.6), st('pill', font='Sans-I', size=7.6, color=colors.HexColor('#4A5562'), alignment=1))

    def wrap(self, aw, ah):
        self.aw = aw
        _, self.h = self.p.wrap(aw * 0.84, ah)
        self.lw = min(max(self.p.getActualLineWidths0() or [0]) + 18, aw * 0.9)
        return aw, self.h + 12

    def draw(self):
        c = self.canv
        x = (self.aw - self.lw) / 2
        c.setFillColor(C['pill']); c.roundRect(x, 2, self.lw, self.h + 7, 8, fill=1, stroke=0)
        self.p.drawOn(c, (self.aw - self.aw * 0.84) / 2, 5.5)


class Header(Flowable):
    """Thread bar: avatar disc + thread name + small subtitle."""
    def __init__(self, name, sub, fill):
        super().__init__()
        self.name, self.sub, self.fill = name, sub, fill

    def wrap(self, aw, ah):
        self.aw = aw
        return aw, 34

    def draw(self):
        c = self.canv
        c.setFillColor(self.fill); c.roundRect(0, 4, self.aw, 26, 6, fill=1, stroke=0)
        c.setFillColor(colors.white); c.circle(15, 17, 8.5, fill=1, stroke=0)
        c.setFillColor(self.fill); c.setFont('Sans-B', 9)
        init = next((ch for ch in self.name if ch.isalnum()), '#').upper()
        c.drawCentredString(15, 13.8, init)
        c.setFillColor(colors.white); c.setFont('Sans-B', 9.6); c.drawString(30, 18.5, self.name[:46])
        c.setFont('Sans', 6.6); c.drawString(30, 9.5, self.sub)


def card(rows, fill, line, aw, pad=7):
    """Rows of flowables in one tinted box. Splits between rows across pages."""
    t = Table([[r] for r in rows], colWidths=[aw])
    t.setStyle(TableStyle([
        ('BACKGROUND', (0, 0), (-1, -1), fill), ('BOX', (0, 0), (-1, -1), 0.9, line),
        ('LEFTPADDING', (0, 0), (-1, -1), pad), ('RIGHTPADDING', (0, 0), (-1, -1), pad),
        ('TOPPADDING', (0, 0), (-1, -1), 4), ('BOTTOMPADDING', (0, 0), (-1, -1), 4),
        ('VALIGN', (0, 0), (-1, -1), 'TOP')]))
    t.spaceBefore, t.spaceAfter = 5, 7
    return t


def chip(text, col):
    return '<font name="Sans-B" size="6.6" color="#%s">%s</font>' % (col.hexval()[2:], text)
