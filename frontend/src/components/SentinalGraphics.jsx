export function StarburstSticker({ size = 52, fill = '#E7F48C', className = '' }) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      height={size}
      viewBox="0 0 64 64"
      width={size}
    >
      <path
        d="M32 3L38.2 21.8L56.5 14.5L46.2 31.2L61 42.5L41.8 43.2L40.5 61L28.5 45.8L10.5 52.5L19.8 35.8L4 24.5L23.2 23.5L25.5 6L32 3Z"
        fill={fill}
        stroke="#111111"
        strokeLinejoin="round"
        strokeWidth="2.8"
      />
    </svg>
  );
}

export function SectionMarker({ label, accent = '#E7F48C' }) {
  return (
    <div className="inline-flex items-center gap-2">
      <span
        aria-hidden="true"
        className="inline-block h-2.5 w-2.5 shrink-0 border-2 border-[#111111]"
        style={{ backgroundColor: accent }}
      />
      <span className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#3f3e3b]">
        {label}
      </span>
    </div>
  );
}

export function SentinalPipelineDiagram({ className = '' }) {
  return (
    <svg
      aria-label="Sentinal safety-first remediation architecture diagram"
      className={`block w-full ${className}`}
      preserveAspectRatio="xMidYMid slice"
      viewBox="0 0 600 260"
    >
      <defs>
        <marker
          id="sentinal-arrow"
          markerHeight="5.5"
          markerWidth="5.5"
          orient="auto-start-reverse"
          refX="8"
          refY="5"
          viewBox="0 0 10 10"
        >
          <path d="M0 1L10 5L0 9z" fill="#111111" />
        </marker>
      </defs>

      <rect fill="#F3F9C6" height="260" width="600" />
      <g stroke="rgba(17,17,17,0.06)" strokeWidth="1">
        <line x1="0" x2="600" y1="65" y2="65" />
        <line x1="0" x2="600" y1="130" y2="130" />
        <line x1="0" x2="600" y1="195" y2="195" />
        <line x1="150" x2="150" y1="0" y2="260" />
        <line x1="300" x2="300" y1="0" y2="260" />
        <line x1="450" x2="450" y1="0" y2="260" />
      </g>

      <rect
        fill="rgba(255,255,255,0.72)"
        height="168"
        rx="12"
        stroke="#111111"
        strokeDasharray="5 4"
        strokeWidth="2"
        width="302"
        x="152"
        y="22"
      />
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="9" fontWeight="700" x="166" y="40">
        DETERMINISTIC SAFETY BOUNDARY
      </text>

      {/* Node 1: Telemetry / White */}
      <rect fill="#111111" height="62" rx="9" width="110" x="21" y="79" />
      <rect fill="#FFFFFF" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="110" x="18" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="73" y="103">
        Prometheus
      </text>
      <text fill="#555550" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="73" y="120">
        3x fail · 8083
      </text>

      <line markerEnd="url(#sentinal-arrow)" stroke="#111111" strokeWidth="2.2" x1="128" x2="165" y1="107" y2="107" />

      {/* Node 2: Gate / Lime */}
      <rect fill="#111111" height="62" rx="9" width="122" x="171" y="79" />
      <rect fill="#E7F48C" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="122" x="168" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="229" y="103">
        Policy Gate
      </text>
      <text fill="#2F2E2B" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="229" y="120">
        Allowlist + Approval
      </text>

      <line markerEnd="url(#sentinal-arrow)" stroke="#111111" strokeWidth="2.2" x1="290" x2="314" y1="107" y2="107" />

      {/* Node 3: Core Engine / Lilac */}
      <rect fill="#111111" height="62" rx="9" width="124" x="320" y="79" />
      <rect fill="#C4A1FF" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="124" x="317" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="379" y="103">
        SSM Runbook
      </text>
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="379" y="120">
        STS · systemctl :8085
      </text>

      <line markerEnd="url(#sentinal-arrow)" stroke="#111111" strokeWidth="2.2" x1="441" x2="469" y1="107" y2="107" />

      {/* Node 4: AI / Output / Mint */}
      <rect fill="#111111" height="62" rx="9" width="110" x="475" y="79" />
      <rect fill="#B9F5C9" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="110" x="472" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="527" y="103">
        Verify &amp; AI
      </text>
      <text fill="#2F2E2B" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="527" y="120">
        Logs · Risk :8000
      </text>

      {/* Bottom Callout Pills */}
      <rect fill="#111111" height="32" rx="8" width="268" x="21" y="213" />
      <rect fill="#FFFFFF" height="32" rx="8" stroke="#111111" strokeWidth="2" width="268" x="18" y="210" />
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="8.5" fontWeight="700" textAnchor="middle" x="152" y="230">
        8 MICROSERVICES · MYSQL 8.4 + FLYWAY
      </text>

      <rect fill="#111111" height="32" rx="8" width="276" x="309" y="213" />
      <rect fill="#EAE0FF" height="32" rx="8" stroke="#111111" strokeWidth="2" width="276" x="306" y="210" />
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="8.5" fontWeight="700" textAnchor="middle" x="444" y="230">
        APPEND-ONLY AUDIT · KILL SWITCH GUARDED
      </text>
    </svg>
  );
}

export function OnboardingFlowDiagram({ className = '' }) {
  return (
    <svg
      aria-label="Sentinal instance onboarding verification flow"
      className={`block w-full ${className}`}
      preserveAspectRatio="xMidYMid slice"
      viewBox="0 0 600 260"
    >
      <defs>
        <marker
          id="onboard-arrow"
          markerHeight="5.5"
          markerWidth="5.5"
          orient="auto-start-reverse"
          refX="8"
          refY="5"
          viewBox="0 0 10 10"
        >
          <path d="M0 1L10 5L0 9z" fill="#111111" />
        </marker>
      </defs>

      <rect fill="#EAE0FF" height="260" width="600" />
      <g stroke="rgba(17,17,17,0.06)" strokeWidth="1">
        <line x1="0" x2="600" y1="65" y2="65" />
        <line x1="0" x2="600" y1="130" y2="130" />
        <line x1="0" x2="600" y1="195" y2="195" />
        <line x1="150" x2="150" y1="0" y2="260" />
        <line x1="300" x2="300" y1="0" y2="260" />
        <line x1="450" x2="450" y1="0" y2="260" />
      </g>

      <rect
        fill="rgba(255,255,255,0.74)"
        height="164"
        rx="12"
        stroke="#111111"
        strokeDasharray="5 4"
        strokeWidth="2"
        width="560"
        x="20"
        y="24"
      />
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="9" fontWeight="700" x="34" y="42">
        VERIFIED ONBOARDING PIPELINE (NO PLACEHOLDER METRICS)
      </text>

      {/* Step 1 */}
      <rect fill="#111111" height="62" rx="9" width="114" x="37" y="79" />
      <rect fill="#FFFFFF" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="114" x="34" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="91" y="103">
        01 · Register
      </text>
      <text fill="#555550" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="91" y="120">
        EC2 + Account
      </text>

      <line markerEnd="url(#onboard-arrow)" stroke="#111111" strokeWidth="2.2" x1="148" x2="169" y1="107" y2="107" />

      {/* Step 2 */}
      <rect fill="#111111" height="62" rx="9" width="116" x="175" y="79" />
      <rect fill="#E7F48C" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="116" x="172" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="230" y="103">
        02 · IAM Role
      </text>
      <text fill="#2F2E2B" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="230" y="120">
        STS AssumeRole
      </text>

      <line markerEnd="url(#onboard-arrow)" stroke="#111111" strokeWidth="2.2" x1="288" x2="309" y1="107" y2="107" />

      {/* Step 3 */}
      <rect fill="#111111" height="62" rx="9" width="116" x="315" y="79" />
      <rect fill="#C4A1FF" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="116" x="312" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="370" y="103">
        03 · Telemetry
      </text>
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="370" y="120">
        Prometheus Ready
      </text>

      <line markerEnd="url(#onboard-arrow)" stroke="#111111" strokeWidth="2.2" x1="428" x2="449" y1="107" y2="107" />

      {/* Step 4 */}
      <rect fill="#111111" height="62" rx="9" width="112" x="455" y="79" />
      <rect fill="#B9F5C9" height="62" rx="9" stroke="#111111" strokeWidth="2.2" width="112" x="452" y="76" />
      <text fill="#111111" fontFamily="Space Grotesk, sans-serif" fontSize="11.5" fontWeight="700" textAnchor="middle" x="508" y="103">
        04 · Ready
      </text>
      <text fill="#2F2E2B" fontFamily="JetBrains Mono, monospace" fontSize="8" textAnchor="middle" x="508" y="120">
        Live Envelope
      </text>

      <rect fill="#111111" height="32" rx="8" width="270" x="23" y="213" />
      <rect fill="#FFFFFF" height="32" rx="8" stroke="#111111" strokeWidth="2" width="270" x="20" y="210" />
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="8.5" fontWeight="700" textAnchor="middle" x="155" y="230">
        OWNER-SCOPED · EXTERNAL ID TRUST
      </text>

      <rect fill="#111111" height="32" rx="8" width="270" x="313" y="213" />
      <rect fill="#F3F9C6" height="32" rx="8" stroke="#111111" strokeWidth="2" width="270" x="310" y="210" />
      <text fill="#111111" fontFamily="JetBrains Mono, monospace" fontSize="8.5" fontWeight="700" textAnchor="middle" x="445" y="230">
        DEMO + STRESS SIMULATION BUILT IN
      </text>
    </svg>
  );
}
