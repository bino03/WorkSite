/*
 * O carregador único do Google Maps. Uma `Promise` de módulo e um callback só: todos os
 * mapas esperam pela mesma. Antes havia um carregador por componente, cada um com o seu
 * callback, e um segundo mapa a abrir enquanto o script do primeiro ainda carregava
 * esperava por um callback que nunca disparava (o script só chama o do primeiro).
 *
 * Sem `VITE_GOOGLE_MAPS_API_KEY` rejeita, e quem chama mostra uma alternativa em texto.
 */

const CALLBACK = "__worksiteGoogleMapsReady";

let loading: Promise<void> | null = null;

export function hasGoogleMapsKey(): boolean {
  return Boolean(import.meta.env.VITE_GOOGLE_MAPS_API_KEY);
}

export function loadGoogleMaps(): Promise<void> {
  if (window.google?.maps) return Promise.resolve();
  if (loading) return loading;

  const apiKey = import.meta.env.VITE_GOOGLE_MAPS_API_KEY;
  if (!apiKey) return Promise.reject(new Error("VITE_GOOGLE_MAPS_API_KEY não configurada"));

  loading = new Promise<void>((resolve, reject) => {
    (window as unknown as Record<string, () => void>)[CALLBACK] = () => resolve();
    const script = document.createElement("script");
    script.src = `https://maps.googleapis.com/maps/api/js?key=${apiKey}&callback=${CALLBACK}`;
    script.async = true;
    script.defer = true;
    script.setAttribute("data-google-maps", "true");
    script.onerror = () => {
      // Deixa tentar outra vez (rede em baixo, por ex.) em vez de ficar preso na falha.
      loading = null;
      script.remove();
      reject(new Error("Erro ao carregar Google Maps API"));
    };
    document.head.appendChild(script);
  });
  return loading;
}
