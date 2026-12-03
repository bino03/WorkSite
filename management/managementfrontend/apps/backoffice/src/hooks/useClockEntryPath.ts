import { useEffect, useState } from "react";
import { getClockOptions } from "@/services/clockService";

const CAMERA_PATH = "/picar?ler=1";
const CHOICE_PATH = "/picar";

/*
 * Uma chamada por carregamento da app, partilhada: o menu e o cartão do ecrã inicial
 * pedem o mesmo. Uma obra que ligue o GPS depois disto aparece ao recarregar a página.
 */
let options: Promise<boolean> | null = null;

/**
 * Para onde vai o "Picar ponto": com alguma obra a aceitar a localização, para o /picar
 * com a escolha entre QR e localização; sem nenhuma, direto à câmara, como sempre foi.
 */
export function useClockEntryPath(enabled: boolean): string {
  const [path, setPath] = useState(CAMERA_PATH);

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;
    options ??= getClockOptions()
      .then((result) => result.gpsAvailable)
      .catch(() => {
        options = null;
        return false;
      });
    void options.then((gpsAvailable) => {
      if (!cancelled) setPath(gpsAvailable ? CHOICE_PATH : CAMERA_PATH);
    });
    return () => {
      cancelled = true;
    };
  }, [enabled]);

  return path;
}
