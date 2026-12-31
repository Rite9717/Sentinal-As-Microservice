import { Activity, LogOut, Server, ServerCog, Wrench } from 'lucide-react';
import { SectionMarker } from './SentinalGraphics.jsx';

const NAV_ITEMS = [
  { id: 'instances', label: 'Instances', num: '01', icon: Server, accent: 'bg-[#e7f48c]' },
  { id: 'remediations', label: 'Remediations', num: '02', icon: Wrench, accent: 'bg-[#c4a1ff]' },
  { id: 'incidents', label: 'Incidents', num: '03', icon: Activity, accent: 'bg-[#b9f5c9]' },
];

export default function ConsoleShell({
  activeScreen,
  eyebrow,
  title,
  session,
  onNavigate,
  onLogout,
  headerActions,
  children,
}) {
  return (
    <div className="min-h-screen bg-[#faf7f0] text-[#111111]">
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r-[2.5px] border-[#111111] bg-[#f2ede2] px-4 py-5 lg:flex">
        <div className="flex items-center gap-3 rounded-2xl border-2 border-[#111111] bg-white px-3.5 py-3 shadow-[3px_3px_0_#111111]">
          <span className="nb-icon-square h-10 w-10 shrink-0 bg-[#c4a1ff] text-[#111111]">
            <ServerCog size={20} strokeWidth={2.2} />
          </span>
          <div className="min-w-0">
            <p className="font-display text-lg font-bold leading-none tracking-tight">Sentinal</p>
            <p className="mt-1 font-mono text-[9px] font-semibold uppercase tracking-[0.18em] text-[#615f59]">
              Control plane
            </p>
          </div>
        </div>

        <div className="mt-7 px-1">
          <SectionMarker label="Navigation" />
        </div>

        <nav aria-label="Primary navigation" className="mt-3 space-y-2.5">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = activeScreen === item.id;
            return (
              <button
                className={`flex w-full items-center justify-between rounded-xl border-2 border-[#111111] px-3.5 py-2.5 text-left text-sm font-bold transition ${
                  active
                    ? `${item.accent} text-[#111111] shadow-[3px_3px_0_#111111]`
                    : 'bg-white text-[#3f3e3b] hover:-translate-x-0.5 hover:-translate-y-0.5 hover:bg-[#faf7f0] hover:shadow-[3px_3px_0_#111111]'
                }`}
                key={item.id}
                onClick={() => !active && onNavigate?.(item.id)}
                type="button"
              >
                <span className="flex items-center gap-2.5">
                  <Icon size={17} strokeWidth={2.2} />
                  {item.label}
                </span>
                <span className="font-mono text-[10px] font-bold opacity-70">{item.num}</span>
              </button>
            );
          })}
        </nav>

        <div className="mt-auto rounded-2xl border-2 border-[#111111] bg-white p-4 shadow-[4px_4px_0_#111111]">
          <div className="flex items-center gap-3">
            <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl border-2 border-[#111111] bg-[#b9f5c9] font-display text-sm font-bold uppercase text-[#111111]">
              {session.firstName?.[0] || session.email?.[0] || 'O'}
            </span>
            <div className="min-w-0">
              <p className="truncate text-sm font-bold text-[#111111]">{session.firstName || 'Operator'}</p>
              <p className="truncate font-mono text-[10px] text-[#615f59]">{session.email}</p>
            </div>
          </div>
          <button
            className="nb-btn mt-4 w-full bg-[#faf7f0] px-3 py-2 text-xs text-[#111111] hover:bg-[#ffe3e3]"
            onClick={onLogout}
            type="button"
          >
            <LogOut size={14} strokeWidth={2.2} />
            End session
          </button>
        </div>
      </aside>

      <main className="min-h-screen lg:pl-64">
        <header className="sticky top-0 z-20 border-b-[2.5px] border-[#111111] bg-[#faf7f0]/95 px-4 py-3.5 backdrop-blur-sm sm:px-6 lg:px-8">
          <div className="mx-auto flex max-w-[1500px] flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <span className="nb-icon-square h-10 w-10 bg-[#c4a1ff] text-[#111111] lg:hidden">
                <ServerCog size={19} strokeWidth={2.2} />
              </span>
              <div>
                <SectionMarker label={eyebrow} />
                <h1 className="mt-1 font-display text-xl font-bold tracking-tight text-[#111111] sm:text-2xl">
                  {title}
                </h1>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <div className="flex items-center gap-1.5 lg:hidden">
                {NAV_ITEMS.map((item) => (
                  <button
                    className={`rounded-lg border-2 border-[#111111] px-2.5 py-1.5 font-mono text-[10px] font-bold uppercase ${
                      activeScreen === item.id ? `${item.accent} shadow-[2px_2px_0_#111111]` : 'bg-white'
                    }`}
                    key={item.id}
                    onClick={() => activeScreen !== item.id && onNavigate?.(item.id)}
                    type="button"
                  >
                    {item.label}
                  </button>
                ))}
              </div>
              {headerActions}
              <button
                aria-label="End session"
                className="nb-btn h-10 w-10 bg-white text-[#111111] lg:hidden"
                onClick={onLogout}
                type="button"
              >
                <LogOut size={16} strokeWidth={2.2} />
              </button>
            </div>
          </div>
        </header>

        <div className="mx-auto max-w-[1500px] px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
          {children}
        </div>
      </main>
    </div>
  );
}
