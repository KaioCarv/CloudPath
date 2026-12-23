export function Skeleton({
  linhas = 3,
  rotulo = 'Carregando',
}: {
  linhas?: number;
  rotulo?: string;
}) {
  return (
    <div role="status" className="flex flex-col gap-3">
      <span className="sr-only">{rotulo}</span>
      {Array.from({ length: linhas }, (_, i) => (
        <div
          key={i}
          className="bg-divisoria rounded-controle h-10 animate-pulse"
          aria-hidden="true"
        />
      ))}
    </div>
  );
}
