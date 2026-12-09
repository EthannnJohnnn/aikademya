/**
 * Shared Trenning-inspired editorial SVG visuals for AIKademya:
 * - ProgressRing: crisp circular gauge in emerald, amber, or cobalt
 * - ModuleIllustration: 3 flat geometric pastel artworks in the AIKademya tricolor theme
 *   (Sky Blue, Warm Butter Amber, Soft Periwinkle-Cobalt)
 */

const RING_COLORS = {
  emerald: "#12B76A",
  amber: "#F59E0B",
  cobalt: "#2548B5",
  muted: "#98A2B3",
};

export function ProgressRing({
  value = 0,
  size = 20,
  strokeWidth = 2.6,
  tone = "emerald",
  className = "",
}) {
  const clamped = Math.max(0, Math.min(100, Number(value) || 0));
  const radius = (size - strokeWidth) / 2;
  const circumference = 2 * Math.PI * radius;
  const offset = circumference - (clamped / 100) * circumference;
  const stroke = RING_COLORS[tone] || RING_COLORS.emerald;

  return (
    <svg
      width={size}
      height={size}
      viewBox={`0 0 ${size} ${size}`}
      fill="none"
      aria-hidden="true"
      focusable="false"
      className={`progress-ring ${className}`.trim()}
    >
      <circle
        cx={size / 2}
        cy={size / 2}
        r={radius}
        stroke="#EAECF0"
        strokeWidth={strokeWidth}
      />
      {clamped > 0 && (
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          stroke={stroke}
          strokeWidth={strokeWidth}
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={offset}
          transform={`rotate(-90 ${size / 2} ${size / 2})`}
        />
      )}
    </svg>
  );
}

/**
 * Flat geometric classroom-themed SVG cover art in 3 cohesive pastel palettes.
 * Variant 0: Sky Blue — Guided Lesson Slides & Notes
 * Variant 1: Butter Amber — Diagnostic Checklist & Rubric
 * Variant 2: Periwinkle Cobalt — Classroom Scenarios & Open Folio
 */
export function ModuleIllustration({ variant = 0, className = "" }) {
  const index = Math.abs(Number(variant) || 0) % 3;

  if (index === 0) {
    return (
      <svg
        viewBox="0 0 320 140"
        fill="none"
        aria-hidden="true"
        focusable="false"
        className={`module-illustration is-sky ${className}`.trim()}
      >
        <rect width="320" height="140" fill="#BCE5FF" />
        {/* Soft background geometric shapes */}
        <circle cx="272" cy="28" r="40" fill="#A2DAFE" />
        <circle cx="48" cy="126" r="36" fill="#D5EEFF" />
        {/* Floating white lesson board */}
        <g transform="translate(88 22) rotate(-3)">
          <rect x="0" y="0" width="156" height="98" rx="10" fill="#FFFFFF" stroke="#2548B5" strokeWidth="2" />
          <rect x="0" y="0" width="156" height="22" rx="10" fill="#EEF4FF" />
          <path d="M0 16 H156 V22 H0 Z" fill="#EEF4FF" />
          <circle cx="14" cy="11" r="3.5" fill="#F59E0B" />
          <circle cx="25" cy="11" r="3.5" fill="#12B76A" />
          <circle cx="36" cy="11" r="3.5" fill="#2548B5" />
          {/* Left column slide block */}
          <rect x="14" y="34" width="56" height="50" rx="6" fill="#FFF4D6" stroke="#F59E0B" strokeWidth="1.5" />
          <path d="M36 51 L51 59 L36 67 Z" fill="#F59E0B" />
          {/* Right column lesson lines */}
          <rect x="82" y="36" width="58" height="7" rx="3.5" fill="#2548B5" />
          <rect x="82" y="50" width="48" height="5" rx="2.5" fill="#98A2B3" />
          <rect x="82" y="61" width="54" height="5" rx="2.5" fill="#CBD5E1" />
          <rect x="82" y="74" width="38" height="8" rx="4" fill="#12B76A" />
        </g>
        {/* Floating emerald badge */}
        <g transform="translate(226 68) rotate(6)">
          <rect x="0" y="0" width="46" height="46" rx="10" fill="#FFFFFF" stroke="#12B76A" strokeWidth="2" />
          <circle cx="23" cy="23" r="13" fill="#ECFDF3" />
          <path d="M17 23.5 L21 27.5 L29.5 19" stroke="#12B76A" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" />
        </g>
        {/* Floating amber pill */}
        <rect x="46" y="76" width="42" height="16" rx="8" fill="#F59E0B" transform="rotate(-8 46 76)" />
        <rect x="55" y="82" width="24" height="4" rx="2" fill="#FFFFFF" transform="rotate(-8 46 76)" />
      </svg>
    );
  }

  if (index === 1) {
    return (
      <svg
        viewBox="0 0 320 140"
        fill="none"
        aria-hidden="true"
        focusable="false"
        className={`module-illustration is-amber ${className}`.trim()}
      >
        <rect width="320" height="140" fill="#FFE2A4" />
        <circle cx="268" cy="116" r="44" fill="#FFD37A" />
        <circle cx="52" cy="24" r="32" fill="#FFEDBF" />
        {/* Main checklist sheet */}
        <g transform="translate(92 16) rotate(-5)">
          <rect x="0" y="8" width="136" height="108" rx="10" fill="#FFFFFF" stroke="#2548B5" strokeWidth="2" />
          <rect x="44" y="0" width="48" height="16" rx="6" fill="#2548B5" />
          {/* Check row 1 */}
          <rect x="16" y="30" width="16" height="16" rx="4" fill="#ECFDF3" stroke="#12B76A" strokeWidth="1.5" />
          <path d="M20 38 L23 41 L28.5 35" stroke="#12B76A" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
          <rect x="42" y="33" width="76" height="6" rx="3" fill="#344054" />
          <rect x="42" y="42" width="52" height="4" rx="2" fill="#CBD5E1" />
          {/* Check row 2 */}
          <rect x="16" y="56" width="16" height="16" rx="4" fill="#ECFDF3" stroke="#12B76A" strokeWidth="1.5" />
          <path d="M20 64 L23 67 L28.5 61" stroke="#12B76A" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
          <rect x="42" y="59" width="68" height="6" rx="3" fill="#344054" />
          <rect x="42" y="68" width="44" height="4" rx="2" fill="#CBD5E1" />
          {/* Check row 3 */}
          <rect x="16" y="82" width="16" height="16" rx="4" fill="#EEF4FF" stroke="#2548B5" strokeWidth="1.5" />
          <rect x="42" y="85" width="72" height="6" rx="3" fill="#2548B5" />
          <rect x="42" y="94" width="40" height="4" rx="2" fill="#CBD5E1" />
        </g>
        {/* Floating mini chart card */}
        <g transform="translate(216 32) rotate(7)">
          <rect x="0" y="0" width="60" height="50" rx="8" fill="#FFFFFF" stroke="#12B76A" strokeWidth="1.8" />
          <rect x="10" y="28" width="8" height="14" rx="3" fill="#BCE5FF" />
          <rect x="24" y="20" width="8" height="22" rx="3" fill="#2548B5" />
          <rect x="38" y="12" width="8" height="30" rx="3" fill="#12B76A" />
        </g>
      </svg>
    );
  }

  return (
    <svg
      viewBox="0 0 320 140"
      fill="none"
      aria-hidden="true"
      focusable="false"
      className={`module-illustration is-periwinkle ${className}`.trim()}
    >
      <rect width="320" height="140" fill="#C7D7FE" />
      <circle cx="58" cy="120" r="42" fill="#B2C7FD" />
      <circle cx="274" cy="24" r="34" fill="#DCE6FF" />
      {/* Open classroom folio book */}
      <g transform="translate(72 28) rotate(-2)">
        <rect x="0" y="10" width="84" height="82" rx="8" fill="#FFFFFF" stroke="#2548B5" strokeWidth="2" />
        <rect x="84" y="10" width="84" height="82" rx="8" fill="#FFFFFF" stroke="#2548B5" strokeWidth="2" />
        <line x1="84" y1="12" x2="84" y2="90" stroke="#2548B5" strokeWidth="2" />
        {/* Left page content */}
        <rect x="14" y="24" width="54" height="22" rx="5" fill="#EEF4FF" />
        <rect x="22" y="32" width="38" height="6" rx="3" fill="#2548B5" />
        <rect x="14" y="54" width="56" height="5" rx="2.5" fill="#98A2B3" />
        <rect x="14" y="65" width="46" height="5" rx="2.5" fill="#CBD5E1" />
        <rect x="14" y="76" width="34" height="5" rx="2.5" fill="#CBD5E1" />
        {/* Right page scenario cards */}
        <rect x="98" y="24" width="56" height="24" rx="5" fill="#ECFDF3" stroke="#12B76A" strokeWidth="1.5" />
        <circle cx="110" cy="36" r="5" fill="#12B76A" />
        <rect x="120" y="33" width="26" height="5" rx="2.5" fill="#067647" />
        <rect x="98" y="56" width="56" height="24" rx="5" fill="#FFF9EB" stroke="#F59E0B" strokeWidth="1.5" />
        <circle cx="110" cy="68" r="5" fill="#F59E0B" />
        <rect x="120" y="65" width="28" height="5" rx="2.5" fill="#B45309" />
      </g>
      {/* Floating amber bookmark flag */}
      <g transform="translate(242 66) rotate(8)">
        <rect x="0" y="0" width="36" height="44" rx="8" fill="#F59E0B" />
        <path d="M11 16 H25 M11 24 H21" stroke="#FFFFFF" strokeWidth="2.5" strokeLinecap="round" />
      </g>
    </svg>
  );
}
