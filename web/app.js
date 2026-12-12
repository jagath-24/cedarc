'use strict';

// ── Example presets ───────────────────────────────────────────────────────────

const FACTORIAL_PRESET =
`int fact(int n) { if (n <= 1) return 1; return n * fact(n - 1); }
int main() { print(fact(6)); return 0; }`;

const ARRAYS_PRESET =
`int main() { int a[4]; int i = 0; while (i < 4) { a[i] = i * i; i = i + 1; } print(a[3]); return 0; }`;

const LOOPS_PRESET =
`int main() { int sum = 0;  int i = 0; for (i = 0; i < 5; i = i + 1) { sum = sum + i; } print(sum); return 0; }`;

const STRING_DEMO_PRESET =
`int main() {
    string name;
    name = readString();
    string greeting;
    greeting = "Hello, " + name + "!";
    print(greeting);
    print(length(greeting));
    int i;
    i = 0;
    while (i < length(name)) {
        print(charAt(name, i));
        i = i + 1;
    }
    return 0;
}`;

const PRESETS = {
  factorial:   FACTORIAL_PRESET,
  arrays:      ARRAYS_PRESET,
  loops:       LOOPS_PRESET,
  string_demo: STRING_DEMO_PRESET,
};

// ── CodeMirror editor ─────────────────────────────────────────────────────────

const editor = CodeMirror.fromTextArea(document.getElementById('editor'), {
  mode:        'text/x-csrc',
  theme:       'dracula',
  lineNumbers: true,
  indentUnit:  2,
  tabSize:     2,
  indentWithTabs: false,
  lineWrapping: false,
  autofocus:   true,
});

editor.setValue(FACTORIAL_PRESET);

// ── DOM refs ──────────────────────────────────────────────────────────────────

const runBtn        = document.getElementById('runBtn');
const optToggle     = document.getElementById('optToggle');
const bytecodeToggle = document.getElementById('bytecodeToggle');
const maxStepsInput = document.getElementById('maxSteps');
const presetSelect  = document.getElementById('preset');
const editorWrapper = document.getElementById('editorWrapper');
const outputBox     = document.getElementById('outputBox');
const bytecodePane  = document.getElementById('bytecodePane');
const bytecodeHeader = document.getElementById('bytecodeHeader');
const bytecodeBox   = document.getElementById('bytecodeBox');
const inputArea     = document.getElementById('inputArea');

// ── Preset selector ───────────────────────────────────────────────────────────

presetSelect.addEventListener('change', () => {
  const src = PRESETS[presetSelect.value];
  if (src) editor.setValue(src);
});

// ── Run ───────────────────────────────────────────────────────────────────────

runBtn.addEventListener('click', async () => {
  const source   = editor.getValue();
  const opt      = optToggle.checked;
  const bytecode = bytecodeToggle.checked;
  const maxStepsRaw = parseInt(maxStepsInput.value, 10);
  const maxSteps = Number.isFinite(maxStepsRaw) && maxStepsRaw > 0 ? maxStepsRaw : 1000000;
  const input    = inputArea.value;

  // Trigger scanning animation
  editorWrapper.classList.add('running');
  runBtn.disabled = true;

  let data;
  try {
    const res = await fetch('/run', {
      method:  'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ source, opt, bytecode, maxSteps, input }),
    });
    data = await res.json();
  } catch (err) {
    data = { success: false, output: '', bytecode: '', error: 'Network error: ' + err.message };
  } finally {
    editorWrapper.classList.remove('running');
    runBtn.disabled = false;
  }

  // Populate output panel
  outputBox.textContent = data.output || '';

  // Determine whether the bytecode/error panel should be visible
  const hasError    = !data.success && data.error;
  const hasBytecode = bytecode && data.bytecode;
  const showPanel   = hasError || hasBytecode;

  if (hasError) {
    bytecodePane.classList.add('error-mode');
    bytecodeHeader.classList.add('error-mode');
    bytecodeHeader.textContent = 'ERROR';
    bytecodeBox.textContent = data.error || '';
  } else {
    bytecodePane.classList.remove('error-mode');
    bytecodeHeader.classList.remove('error-mode');
    bytecodeHeader.textContent = 'BYTECODE';
    bytecodeBox.textContent = data.bytecode || '';
  }

  if (showPanel) {
    bytecodePane.classList.remove('hidden');
  } else {
    bytecodePane.classList.add('hidden');
  }
});

// ── Initial state: hide bytecode panel ───────────────────────────────────────
bytecodePane.classList.add('hidden');
