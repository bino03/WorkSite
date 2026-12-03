import api from "@/api";
import type { TimeDirection, TimeEntry } from "@/types/attendance";

/*
 * Picagem por QR (fase 5 da assiduidade) e por localização (V57), `/attendance/clock`. As rotas do
 * funcionário (`preview`, `clock`, `me/today`, `options`, `gps/**`) são `ADMIN` ou `EMPLOYEE` e agem
 * sempre sobre quem tem a sessão — nunca levam um id de perfil. As de `codes` e `settings` são
 * só `ADMIN`. Sem try/catch: os erros sobem até ao `ErrorHandler` do componente.
 */

export interface ClockPreview {
  enterpriseId: string;
  enterpriseName: string;
  /** O que o próximo toque vai picar: o contrário da última picagem de hoje. */
  nextDirection: TimeDirection;
  today: TimeEntry[];
}

export interface ClockCode {
  enterpriseId: string;
  enterpriseName: string;
  /** O que o QR codifica: `<frontend>/picar?c=<código>`. */
  url: string;
  /** Quando foi gerado o QR atual — muda a cada "Gerar novo QR". */
  generatedAt: string;
}

export async function previewClock(code: string): Promise<ClockPreview> {
  const response = await api.get<ClockPreview>("/attendance/clock/preview", { params: { code }, skipErrorNotification: true });
  return response.data;
}

/** `direction` é o que a página mostrou — o backend recusa com `ATT_023` se já não bater. */
export async function clockIn(code: string, direction: TimeDirection): Promise<TimeEntry> {
  const response = await api.post<TimeEntry>("/attendance/clock", { code, direction }, { skipErrorNotification: true });
  return response.data;
}

export async function myTodayEntries(): Promise<TimeEntry[]> {
  const response = await api.get<TimeEntry[]>("/attendance/clock/me/today");
  return response.data;
}

/** null = a obra ainda não tem QR (204). Ler não cria — cria-se com `generateClockCode`. */
export async function getClockCode(enterpriseId: string): Promise<ClockCode | null> {
  const response = await api.get<ClockCode>(`/attendance/clock/codes/${enterpriseId}`);
  return response.status === 204 ? null : response.data;
}

export async function getClockQrPng(enterpriseId: string): Promise<Blob> {
  const response = await api.get(`/attendance/clock/codes/${enterpriseId}/qr.png`, { responseType: "blob" });
  return response.data as Blob;
}

/** Cria o QR da obra, ou substitui o atual — o antigo deixa de picar logo. */
export async function generateClockCode(enterpriseId: string): Promise<ClockCode> {
  const response = await api.post<ClockCode>(`/attendance/clock/codes/${enterpriseId}`);
  return response.data;
}

// ── Métodos de picagem da obra (V57, só ADMIN) ──────────────

export interface ClockSettings {
  enterpriseId: string;
  qrEnabled: boolean;
  gpsEnabled: boolean;
  /** Raio à volta das coordenadas da obra, 25-1000 m. */
  gpsRadiusM: number;
  /** A localização da obra tem latitude e longitude — sem elas o GPS não se liga (`ATT_031`). */
  hasCoordinates: boolean;
}

export type ClockSettingsUpdate = Pick<ClockSettings, "qrEnabled" | "gpsEnabled" | "gpsRadiusM">;

/** Sem configuração gravada devolve os valores por omissão (QR ligado, GPS desligado, 100 m). Ler não cria. */
export async function getClockSettings(enterpriseId: string): Promise<ClockSettings> {
  const response = await api.get<ClockSettings>(`/attendance/clock/settings/${enterpriseId}`);
  return response.data;
}

export async function updateClockSettings(enterpriseId: string, settings: ClockSettingsUpdate): Promise<ClockSettings> {
  const response = await api.put<ClockSettings>(`/attendance/clock/settings/${enterpriseId}`, settings);
  return response.data;
}

// ── Picar por localização (V57) ─────────────────────────────

export interface ClockOptions {
  /** Há pelo menos uma obra aberta com picagem por localização e coordenadas. */
  gpsAvailable: boolean;
}

export interface GpsPosition {
  latitude: number;
  longitude: number;
  /** Raio de incerteza que o browser declara, em metros inteiros (arredondado para cima). */
  accuracyM: number;
}

export interface GpsCandidate {
  enterpriseId: string;
  enterpriseName: string;
  distanceM: number;
  radiusM: number;
}

export interface GpsClockPreview {
  /** As obras em cujo raio está, com precisão suficiente — da mais perto para a mais longe. */
  candidates: GpsCandidate[];
  /** Só sem candidatas: a obra mais próxima (sem as coordenadas dela). */
  nearest: { enterpriseName: string; distanceM: number; radiusM: number } | null;
  /** Sem candidatas, mas dentro de algum raio com precisão pior do que ele. */
  inaccurate: boolean;
  nextDirection: TimeDirection;
  today: TimeEntry[];
}

export async function getClockOptions(): Promise<ClockOptions> {
  const response = await api.get<ClockOptions>("/attendance/clock/options");
  return response.data;
}

/** POST e não GET: a posição não vai num URL. Estar fora não é erro — a lista vem vazia. */
export async function previewGpsClock(position: GpsPosition): Promise<GpsClockPreview> {
  const response = await api.post<GpsClockPreview>("/attendance/clock/gps/preview", position, {
    skipErrorNotification: true,
  });
  return response.data;
}

/** O backend recalcula distância e precisão a partir desta posição: nunca confia no preview. */
export async function gpsClockIn(enterpriseId: string, position: GpsPosition, direction: TimeDirection): Promise<TimeEntry> {
  const response = await api.post<TimeEntry>(
    "/attendance/clock/gps",
    { enterpriseId, ...position, direction },
    { skipErrorNotification: true },
  );
  return response.data;
}
