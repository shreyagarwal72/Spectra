#!/usr/bin/env bash
set -euo pipefail

SCREENS_DIR="app/src/main/kotlin/app/spectra/tweaker/ui/screens"
ERRORS=0

check_pattern() {
  local label="$1"
  local pattern="$2"
  local exclude_regex="${3:-}"
  local matches

  if [ -n "$exclude_regex" ]; then
    matches=$(grep -rnE "$pattern" "$SCREENS_DIR" | grep -vE "$exclude_regex" || true)
  else
    matches=$(grep -rnE "$pattern" "$SCREENS_DIR" || true)
  fi

  if [ -n "$matches" ]; then
    echo "ERROR [$label]:"
    echo "$matches"
    echo ""
    ERRORS=1
  fi
}

check_pattern "Icons.Default (use Icons.Rounded / Icons.AutoMirrored.Rounded)" "Icons\.Default\.|Icons\.AutoMirrored\.Filled\."
check_pattern "Hardcoded Color(0x...) outside SpectraTheme.kt and TerminalScreen.kt" "Color\(0x" "TerminalScreen\.kt:"
check_pattern "Raw Switch( (use PetalSwitch / IconSwitch / PetalRowGroup.toggle)" "\bSwitch\("
check_pattern "Raw Slider( (use PetalSlider)" "\bSlider\("
check_pattern "Raw FilterChip( (use PetalFilterChip)" "\bFilterChip\("
check_pattern "Bordered buttons (use PetalButton / PetalTonalButton)" "\b(PetalOutlinedButton|OutlinedButton)\("
check_pattern "Raw Card( (use PetalGroupContainerCard / PetalHeroCard / PetalActionCard)" "\bCard\("
check_pattern "Raw ListItem( (use PetalGroupRow / PetalGroupListRow / PetalRowGroup)" "\bListItem\("
check_pattern "HorizontalDivider inside screens (use spaced PetalRowGroup rows)" "HorizontalDivider\("

check_pattern "OutlinedTextField (use PetalGroupTextFieldRow instead)" "\\bOutlinedTextField\\(" "TerminalScreen\\.kt:|ScreensaverScreen\\.kt:|WalkieTalkieScreen\\.kt:"
check_pattern "OutlinedCard / OutlinedIconButton (use Petal card/icon equivalents)" "\\bOutlined(Card|IconButton)\\("
check_pattern "BorderStroke / .border() incl. chained calls (use elevation/surface instead)" "\\bBorderStroke\\(|\\.border\\("

if [ "$ERRORS" -ne 0 ]; then
  echo "M3E UI guardrail check FAILED."
  exit 1
fi

echo "M3E UI guardrail check PASSED."
