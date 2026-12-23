export function Logo() {
  return (
    <span className="text-primaria inline-flex items-center gap-2">
      <svg
        viewBox="0 0 32 32"
        className="size-8"
        fill="none"
        stroke="currentColor"
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
      >
        <path d="M9 24.5a6 6 0 0 1-.6-11.97A8 8 0 0 1 23.7 12 6.3 6.3 0 0 1 23 24.5" />
        <path d="M16 29v-6.5m0 0-4-4.5m4 4.5 4-4.5" />
        <circle cx="12" cy="17" r="1.6" fill="currentColor" />
        <circle cx="20" cy="17" r="1.6" fill="currentColor" />
      </svg>
      <span className="text-texto text-secao font-semibold tracking-tight">CloudPath</span>
    </span>
  );
}
