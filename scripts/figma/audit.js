// Figma "화면" 페이지 규격 검사.
// figma_execute에 그대로 넣어 실행(읽기 전용)
// 화면을 고친 뒤 실행해 나온 곳 수정
// 눈으로 하는 점검을 대신하지 않음
// 잡는 것: 칩 좌우 안쪽, 손으로 찍은 부품, 규격에 없는 글자·모서리·안쪽 여백, 변수를 안 쓴 색, 라이트·다크가 뒤바뀐 부품과 색, 디자인 시스템의 테마 짝.
if (figma.root.name !== '1일 1일기') throw new Error('wrong file');
await figma.loadAllPagesAsync();
figma.skipInvisibleInstanceChildren = true;
const page = figma.root.children.find((p) => p.name === '화면');
// 18은 고르기 줄로 끝나는 시트 아래 안쪽(`docs/design.md` 바텀 시트)
const spacing = new Set([0, 1, 2, 3, 4, 6, 8, 10, 12, 14, 16, 18, 20, 24, 28, 32, 34, 36, 40, 56, 70]);
const radii = new Set([0, 8, 10, 12, 14, 16, 20, 28, 999]);
const types = new Set(['28/38/Bold', '22/30/Bold', '20/28/Bold', '22/28/Medium', '28/34/Regular', '17/24/SemiBold', '17/28/Regular',
  '15/22/Regular', '15/22/SemiBold', '14/20/Medium', '13/18/Regular', '13/18/Medium', '12/16/Medium',
  // 안드로이드 하단 탭·레일 이름(`tabLabel`)
  '11/14/Medium',
  // 합계 칸 숫자(`docs/design.md` 합계 칸)
  '22/28/SemiBold']);
// 값을 일부러 다르게 둔 자리: 기분 묶음 이름은 첫 얼굴 선에 맞춘 계산값, 글꼴·글자 크기 견본은 그 크기를 그대로 보임,
// 체크 상자 모서리는 변의 25%(ChecklistMarks), 알림 그림의 앱 아이콘은 시스템 모양
// 연속 기록 불 이모지는 글자가 아닌 그림 글자라 글자 스타일·색 변수 없음
const intended = /^(묶음 이름|font-preview|reading|check-box|app-icon|불 이모지)$/;
// 칩 움직임 장면은 커지는 중간 크기를 그대로 보임
// 줄여 그린 위젯(미리보기, 설정의 홈 화면 그림)과 휴대폰 배경화면(WG1)은 제외. 실제 크기 위젯은 WG2~WG6에서 검사
const skip = (n) => {
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) {
    if (/설명|로띠|보관|진행 현황|화면 흐름 지도|칩 움직임|^미리보기 · |^홈 화면 그림$|^WG1 · |^mark\/|^status|^시스템/.test(p.name)) return true;
  }
  return false;
};
const path = (n) => {
  const names = [];
  for (let p = n; p && p.type !== 'PAGE' && names.length < 3; p = p.parent) names.push(p.name.replace(/⁠/g, '').slice(0, 14));
  return names.join(' < ');
};
const dark = (n) => {
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) if (p.name.includes('다크')) return true;
  return false;
};
// 공유 그림 전용 글자 스타일은 앱 글자 단계에서 제외
const shareStyles = new Map((await figma.getLocalTextStylesAsync()).map((s) => [s.id, s.name]));
const shareType = (n, key) => {
  const style = shareStyles.get(n.textStyleId);
  if (style === 'shareMark' && key === '10/14/Medium') return n.parent.name === '앱 표시';
  return style === 'shareDate' && key === '11/16/Regular' && /^(미리보기|공유 이미지)/.test(n.parent.name);
};
// 얼굴을 줄이거나 키우면 선도 함께 변함. 앱 규칙은 `moodFaceLine`
const faceLine = (size) => Math.max(0.8 + size / 55, (size * 1.6) / 44);
const wrongFaceLine = (n) => /^mood\/(?!none)/.test(n.name) && n.width >= 15 &&
  n.findAll((v) => v.type === 'VECTOR' && v.strokes.length > 0).some((v) => Math.abs(v.strokeWeight - faceLine(n.width)) > 0.1);
const sheet = (n) => /^(sheet|시트|광고 안내 시트|시트\/모든 혜택)$/.test(n.name);
const calculatedPadding = (n, side, value) => {
  // 시트 제목은 위 12에 높이 48인 줄과 글자 28의 차이 절반을 더한 자리
  if (sheet(n) && side === 'paddingTop') return value === 22 && n.children.some((c) => c.name === 'nav/x' && c.y === 12);
  // 서식 도구 여덟 칸을 가운데에 배치
  if (n.name === 'format-toolbar' && (side === 'paddingLeft' || side === 'paddingRight')) {
    if (n.width <= 680) return value === (n.width - 8 * 44) / 2;
    const glass = n.children.find((c) => c.name === 'glass');
    return glass && glass.width === 680 && glass.x === (n.width - 680) / 2 &&
      value === glass.x + 4 && n.primaryAxisAlignItems === 'CENTER' && n.itemSpacing === 2;
  }
  // 배지 그림 왼쪽의 투명한 여백 2.5를 뺀 값
  return n.name === '배지 칩' && side === 'paddingLeft' && value === 11.5;
};
const found = {};
const report = (kind, n, value) => {
  found[kind] = found[kind] || { count: 0, examples: [] };
  found[kind].count += 1;
  if (found[kind].examples.length < 5) found[kind].examples.push(`${n.id} ${path(n)} ${value}`);
};
// 그림(SVG를 들여온 그룹 안 벡터, 기분 얼굴, 기분 테마 그림, 클레이 얼굴 꾸미기, 테마 화면의 작은 홈 그림)과 사진 견본 안은 색 변수를 쓰지 않음
// 기념일 카드 그림은 자료 그림이라 칸 모서리 4(데이터 표시 규격)
const art = (n) => {
  if ((n.type === 'VECTOR' || n.type === 'BOOLEAN_OPERATION') && n.parent && n.parent.type === 'GROUP') return true;
  if (/^(skin|nose|crayon)$/.test(n.name)) return true;
  for (let p = n.parent; p && p.type !== 'PAGE'; p = p.parent) if (/^(photo|photo-grid|gallery|얼굴|미리보기 얼굴|머리 스타일 격자|모드 그림|그림)$/.test(p.name)) return true;
  // 키 작은 폰의 결제 화면은 배지 묶음을 비율로 줄임(PlusScreen)
  for (let p = n.parent; p && p.type !== 'PAGE'; p = p.parent) if (p.name === 'Plus 배지 묶음' && /작은 폰/.test(path(p))) return true;
  return false;
};
// 견본 색(테마 색·피부톤·직접 고르기 색 판)은 고를 색 자체라 색 변수가 아님
// 사진 크게 보기 바탕은 사진 뷰어처럼 검정, 시스템 창 딤은 운영체제 값, 구역 바탕은 캔버스 정리용
const rawColor = (n) => {
  if (n.type === 'SECTION' || /^(견본\/|테마 견본|S3-a · .*사진|system-)/.test(n.name)) return true;
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) if (/^(피부톤|색 판|색상 띠)$/.test(p.name)) return true;
  return false;
};
// 위젯 구역: 배경을 뺀 아이폰 위젯은 시스템이 칠하는 색, 테마 색 견본은 고른 색에서 나온 옅은 색, 꾸미기는 기분 테마 그림
const widgetColors = [
  [/^07 아이폰 색조와 투명$/, new Set(['#ffffff', '#ccbdff', '#121217', '#1f143d'])],
  [/^테마 색 바탕$/, new Set(['#fae2e5', '#e1ece3', '#e0eaf4'])],
];
const hex = (c) => '#' + ['r', 'g', 'b'].map((k) => Math.round(c[k] * 255).toString(16).padStart(2, '0')).join('');
const widgetColor = (n, fill) => {
  if (n.type === 'FRAME' && n.parent.type === 'SECTION') {
    // 견본을 올려 둔 판
    if (hex(fill.color) === '#edeef2') return true;
  }
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) {
    if (/^기분 테마 · /.test(p.name)) return true;
    if (widgetColors.some(([name, colors]) => name.test(p.name) && colors.has(hex(fill.color)))) return true;
  }
  return false;
};
// 내보내기 쪽·표지 견본은 인쇄 쪽을 줄여 그린 그림이라 글자·모서리·종이색이 화면 규격 밖
const samples = new Set();
for (const i of page.findAll((x) => x.type === 'INSTANCE' && !x.id.startsWith('I'))) {
  const main = await i.getMainComponentAsync();
  const owner = main && main.parent && main.parent.type === 'COMPONENT_SET' ? main.parent.name : main ? main.name : '';
  if (/^(쪽 견본|표지 견본)/.test(owner)) samples.add(i.id);
}
const inSample = (n) => {
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) if (samples.has(p.id)) return true;
  return false;
};
for (const n of page.findAll((x) => x.visible !== false && !skip(x) && !intended.test(x.name) && !art(x) && !inSample(x))) {
  if (n.type === 'INSTANCE') {
    const main = await n.getMainComponentAsync();
    const set = main && main.parent && main.parent.type === 'COMPONENT_SET' ? main.parent.name : '';
    if (set === '칩') {
      const shown = n.children.filter((c) => c.visible);
      const left = shown[0] && shown[0].type === 'TEXT' ? 12 : 10;
      // 아이콘만 있는 칩(초기화)은 양옆 10
      const right = shown.some((c) => c.type === 'TEXT') ? 12 : 10;
      const height = n.parent.name === 'filters' ? 36 : 32;
      if (n.paddingLeft !== left || n.paddingRight !== right || Math.round(n.height) !== height) report('칩 규격', n, `${n.paddingLeft}/${n.paddingRight} 높이 ${n.height}`);
    }
    if (wrongFaceLine(n)) report('기분 얼굴 선 굵기', n, n.name);
    if (main && main.name.includes('테마=') && main.name.includes('다크') !== dark(n)) report('테마가 다른 부품', n, main.name);
  }
  if (n.type === 'FRAME' && !n.id.startsWith('I') && /^(chip|button\/|btn|toggle|toast)/i.test(n.name)) report('손으로 찍은 부품', n, n.name);
  // 큰 글자 견본은 위젯에서 허용하는 1.3배까지 키운 값
  if (n.type === 'TEXT' && !n.parent.name.startsWith('큰 글자 · ') && n.fontName !== figma.mixed && n.fontSize !== figma.mixed) {
    const key = `${n.fontSize}/${n.lineHeight.value || 'auto'}/${n.fontName.style}`;
    if (!types.has(key) && !shareType(n, key)) report('글자 규격', n, key);
    // 합계 칸 숫자는 `numeral` 굵기만 바꾼 값이라 글자 스타일이 따로 없음
    if (!n.textStyleId && key !== '22/28/SemiBold') report('글자 스타일 없음', n, key);
  }
  // 하단 탭 칸은 알약이 넘치는 폭을 더한 계산값(화면 20 + 7, 바 위 13 + 4)
  if ('layoutMode' in n && n.layoutMode !== 'NONE' && n.name !== 'tab-bar') {
    // 40 넘는 값은 상단바·홈 표시줄·닫기 버튼 자리를 비우는 값이라 간격 단계로 보지 않음
    for (const side of ['paddingLeft', 'paddingRight', 'paddingTop', 'paddingBottom']) {
      const v = n[side];
      if (v <= 40 && !spacing.has(v) && !calculatedPadding(n, side, v)) report('안쪽 여백', n, side + ' ' + v);
    }
  }
  if (n.type === 'FRAME' && n.cornerRadius !== figma.mixed && !radii.has(n.cornerRadius) && n.cornerRadius < Math.min(n.width, n.height) / 2) {
    if (!sheet(n) || n.cornerRadius !== 34) report('모서리', n, n.cornerRadius);
  }
  if ('fills' in n && Array.isArray(n.fills) && !n.id.startsWith('I') && !rawColor(n)) {
    for (const f of n.fills) if (f.type === 'SOLID' && f.visible !== false && !f.boundVariables?.color && !widgetColor(n, f)) report('변수 없는 색', n, n.type);
  }
}
// 다크 화면에 라이트 색 변수가 묶이거나 그 반대인 곳. 두 값이 같은 색(기분 등)은 제외
// 기분 색 바탕과 배지 색 바탕 위 글자, 다크 고정 화면은 모드와 무관하게 정한 색
const fixedInk = /기분 색$|^지난 오늘 · .* · 기분$|^미리보기 · 9:16|^eyebrow$|^앱 표시$|다크 고정$/;
const collections = await figma.variables.getLocalVariableCollectionsAsync();
const modeOf = (v) => (/라이트|다크/.exec((collections.find((c) => c.id === v.variableCollectionId) || { name: '' }).name) || [])[0];
const colors = (await figma.variables.getLocalVariablesAsync('COLOR')).filter(modeOf);
const valueOf = (mode, name) => JSON.stringify(Object.values((colors.find((v) => modeOf(v) === mode && v.name === name) || { valuesByMode: {} }).valuesByMode)[0]);
const swapped = new Map(colors.filter((v) => valueOf('라이트', v.name) !== valueOf('다크', v.name)).map((v) => [v.id, v]));
const pictureMode = (n) => {
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) if (/^작은 홈\//.test(p.name)) return p.name.includes('다크');
  return dark(n);
};
const inkFixed = (n) => {
  for (let p = n; p && p.type !== 'PAGE'; p = p.parent) if (fixedInk.test(p.name.replace(/\u2060/g, ''))) return true;
  return false;
};
for (const n of page.findAll((x) => x.type !== 'SECTION' && x.visible !== false && 'fills' in x && x.parent.type !== 'GROUP')) {
  for (const p of [...(Array.isArray(n.fills) ? n.fills : []), ...(Array.isArray(n.strokes) ? n.strokes : [])]) {
    const v = p.visible !== false && p.boundVariables && p.boundVariables.color && swapped.get(p.boundVariables.color.id);
    if (v && (modeOf(v) === '다크') !== pictureMode(n) && !inkFixed(n)) report('모드가 다른 색', n, v.name);
  }
}
// 디자인 시스템: 같은 종류의 라이트·다크 변형이 둘 다 있고 구조가 같아야 테마만 바꿔도 같은 모양
const system = figma.root.children.find((p) => p.name === '디자인 시스템');
for (const set of system.findAll((x) => x.type === 'COMPONENT_SET')) {
  const pairs = {};
  for (const v of set.children) {
    const props = v.variantProperties || {};
    if (!props['테마']) continue;
    const key = Object.entries(props).filter(([k]) => k !== '테마').map(([k, x]) => `${k}=${x}`).join(',');
    pairs[key] = pairs[key] || {};
    pairs[key][props['테마']] = v.children.map((c) => c.name).join(',');
  }
  for (const [key, t] of Object.entries(pairs)) {
    if (!t['라이트'] || !t['다크']) report('테마 짝 없음', set, key);
    else if (t['라이트'] !== t['다크']) report('테마 짝 구조 다름', set, key);
  }
}
return found;
