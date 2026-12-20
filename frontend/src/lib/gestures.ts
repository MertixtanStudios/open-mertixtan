// Open Mertixtan: hand gestures you can add, edit and switch off (Settings > Hand gestures).
// The camera only runs in Vision mode, which you open yourself; nothing here turns it on.
// The tracker (MediaPipe's gesture recognizer) knows these seven hand shapes; each rule
// maps one of them to an action.

export const HAND_SHAPES = {
  Open_Palm: { icon: '✋', tr: 'Açık el', en: 'Open palm' },
  Closed_Fist: { icon: '✊', tr: 'Yumruk', en: 'Fist' },
  Pointing_Up: { icon: '☝', tr: 'Yukarı işaret', en: 'Pointing up' },
  Thumb_Up: { icon: '👍', tr: 'Başparmak yukarı', en: 'Thumb up' },
  Thumb_Down: { icon: '👎', tr: 'Başparmak aşağı', en: 'Thumb down' },
  Victory: { icon: '✌', tr: 'Zafer işareti', en: 'Victory' },
  ILoveYou: { icon: '🤟', tr: 'Seni seviyorum', en: 'I love you' },
} as const;
export type HandShape = keyof typeof HAND_SHAPES;

/** stop: silence it · ask: ask about what the camera sees · command: send your own words */
export type GestureAction = 'stop' | 'ask' | 'command';
/** When the gesture counts: while it talks or thinks, while it's quiet, or both. */
export type GestureWhen = 'busy' | 'idle' | 'any';

export type GestureRule = {
  id: string;
  on: boolean;
  shape: HandShape;
  action: GestureAction;
  text: string; // the question (ask) or the command (command)
  when: GestureWhen;
  hold: number; // ms to hold before it fires
};

export const DEFAULT_GESTURES: GestureRule[] = [
  { id: 'stop', on: true, shape: 'Open_Palm', action: 'stop', text: '', when: 'busy', hold: 600 },
  { id: 'ask', on: true, shape: 'Pointing_Up', action: 'ask', text: 'Bu ne?', when: 'idle', hold: 900 },
];

const KEY = 'mertixtan.gestures';
const shapes = Object.keys(HAND_SHAPES);

export function cleanRule(r: Partial<GestureRule>, i = 0): GestureRule | null {
  if (!r || !shapes.includes(String(r.shape))) return null;
  return {
    id: typeof r.id === 'string' && r.id ? r.id : `g${Date.now()}${i}`,
    on: r.on !== false,
    shape: r.shape as HandShape,
    action: r.action === 'stop' || r.action === 'command' ? r.action : 'ask',
    text: typeof r.text === 'string' ? r.text.slice(0, 300) : '',
    when: r.when === 'busy' || r.when === 'idle' ? r.when : 'any',
    hold: Math.min(3000, Math.max(300, Number(r.hold) || 800)),
  };
}

export function loadGestures(): GestureRule[] {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY) || 'null');
    if (!Array.isArray(saved)) return DEFAULT_GESTURES;
    return saved.map(cleanRule).filter((r): r is GestureRule => r !== null);
  } catch {
    return DEFAULT_GESTURES;
  }
}

export function saveGestures(rules: GestureRule[]): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(rules));
  } catch {
    /* not saved */
  }
}

/** The rule a steady hand shape fires right now, or null. */
export function ruleFor(rules: GestureRule[], shape: string, busy: boolean): GestureRule | null {
  return (
    rules.find((r) => r.on && r.shape === shape && (r.when === 'any' || (r.when === 'busy') === busy)) ?? null
  );
}

export function ruleLabel(r: GestureRule, tr: boolean): { hold: string; done: string } {
  const icon = HAND_SHAPES[r.shape].icon;
  if (r.action === 'stop') return { hold: `${icon} ${tr ? 'Durdurmak için tut' : 'Hold to stop'}`, done: tr ? 'Durdu' : 'Stopped' };
  if (r.action === 'ask') return { hold: `${icon} ${tr ? 'Sormak için tut' : 'Hold to ask'}`, done: tr ? 'Bakıyorum…' : 'Looking…' };
  const t = r.text.length > 22 ? `${r.text.slice(0, 21)}…` : r.text;
  return { hold: `${icon} ${t || (tr ? 'Komut' : 'Command')}`, done: tr ? 'Gönderildi' : 'Sent' };
}
