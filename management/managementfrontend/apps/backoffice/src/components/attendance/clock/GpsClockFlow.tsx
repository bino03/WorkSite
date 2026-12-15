import { useCallback, useEffect, useState } from "react";
import type { CSSProperties } from "react";
import { Alert, Button, Spin } from "antd";
import { EnvironmentOutlined, LoginOutlined, LogoutOutlined, QrcodeOutlined, ReloadOutlined } from "@ant-design/icons";
import { ErrorHandler } from "@/errors/errorHandler";
import { gpsClockIn, previewGpsClock } from "@/services/clockService";
import type { GpsCandidate, GpsClockPreview, GpsPosition } from "@/services/clockService";
import type { TimeDirection, TimeEntry } from "@/types/attendance";

const DIRECTION_LABEL: Record<TimeDirection, string> = { IN: "Entrada", OUT: "Saída" };

/** Uma posição mais velha do que isto não pica: a página pode ter ficado aberta. */
const POSITION_MAX_AGE_MS = 60_000;

type State =
  | { kind: "locating" }
  | { kind: "denied" }
  | { kind: "unavailable" }
  | { kind: "preview"; preview: GpsClockPreview; position: GpsPosition; readAt: number };

interface Props {
  /** Picou: a página mostra o sucesso e recarrega as picagens de hoje. */
  onClocked: (entry: TimeEntry) => void;
  /** "Ler QR da obra": a alternativa em todos os becos sem saída. */
  onUseQr: () => void;
}

const card: CSSProperties = {
  background: "var(--ind-neutral-100)",
  borderRadius: 12,
  boxShadow: "var(--ind-shadow-md)",
  padding: "var(--ind-space-6)",
  display: "flex",
  flexDirection: "column",
  gap: "var(--ind-space-4)",
};

const formatDistance = (meters: number) =>
  meters < 1000 ? `${meters} m` : `${(meters / 1000).toLocaleString("pt-PT", { maximumFractionDigits: 1 })} km`;

/**
 * Picar por localização, no /picar. A posição lê-se só quando o funcionário carrega no
 * botão (nunca em background — RGPD), uma vez por tentativa. O servidor volta a calcular
 * tudo no POST; o preview só serve para o ecrã dizer em que obra está, ou porque não pode.
 */
export function GpsClockFlow({ onClocked, onUseQr }: Props) {
  const [state, setState] = useState<State>({ kind: "locating" });
  const [chosen, setChosen] = useState<GpsCandidate | null>(null);
  const [problem, setProblem] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const locate = useCallback(() => {
    setState({ kind: "locating" });
    setChosen(null);
    setProblem(null);
    if (!navigator.geolocation) {
      setState({ kind: "unavailable" });
      return;
    }
    navigator.geolocation.getCurrentPosition(
      async ({ coords }) => {
        const position: GpsPosition = {
          latitude: coords.latitude,
          longitude: coords.longitude,
          accuracyM: Math.min(10_000, Math.max(1, Math.ceil(coords.accuracy))),
        };
        try {
          const preview = await previewGpsClock(position);
          setState({ kind: "preview", preview, position, readAt: Date.now() });
          if (preview.candidates.length === 1) setChosen(preview.candidates[0]);
        } catch (error) {
          setProblem(ErrorHandler.getMessage(error));
          setState({ kind: "unavailable" });
        }
      },
      (error) => setState({ kind: error.code === error.PERMISSION_DENIED ? "denied" : "unavailable" }),
      { enableHighAccuracy: true, timeout: 20_000, maximumAge: 0 },
    );
  }, []);

  useEffect(() => {
    locate();
  }, [locate]);

  const confirm = async () => {
    if (state.kind !== "preview" || !chosen) return;
    if (Date.now() - state.readAt > POSITION_MAX_AGE_MS) {
      locate();
      return;
    }
    setSaving(true);
    setProblem(null);
    try {
      onClocked(await gpsClockIn(chosen.enterpriseId, state.position, state.preview.nextDirection));
    } catch (error) {
      setProblem(ErrorHandler.getMessage(error));
    } finally {
      setSaving(false);
    }
  };

  const qrButton = (
    <Button size="large" block icon={<QrcodeOutlined />} onClick={onUseQr}>
      Ler QR da obra
    </Button>
  );
  const retryButton = (
    <Button size="large" block icon={<ReloadOutlined />} onClick={locate}>
      Tentar de novo
    </Button>
  );

  if (state.kind === "locating") {
    return (
      <section style={{ ...card, alignItems: "center", textAlign: "center" }}>
        <Spin size="large" />
        <strong>A obter a localização…</strong>
        <p className="ind-card-meta" style={{ margin: 0 }}>
          A sua posição só é lida agora, para confirmar que está na obra.
        </p>
      </section>
    );
  }

  if (state.kind === "denied") {
    return (
      <section style={card}>
        <Alert
          type="warning"
          showIcon
          message="O telemóvel não deu acesso à localização"
          description={
            <>
              <div>iPhone: Definições › Privacidade › Localização › Safari → "Durante a utilização".</div>
              <div>Android: cadeado na barra do endereço › Permissões › Localização → Permitir.</div>
            </>
          }
        />
        {retryButton}
        {qrButton}
      </section>
    );
  }

  if (state.kind === "unavailable") {
    return (
      <section style={card}>
        <Alert type="error" showIcon message={problem ?? "Não foi possível obter a localização"} />
        {retryButton}
        {qrButton}
      </section>
    );
  }

  const { preview, position } = state;
  const direction = preview.nextDirection;

  if (preview.candidates.length === 0) {
    const message = preview.inaccurate
      ? `A localização do telemóvel está imprecisa (±${formatDistance(position.accuracyM)}). Tente ao ar livre ou use o QR.`
      : preview.nearest
        ? `Está a ${formatDistance(preview.nearest.distanceM)} da ${preview.nearest.enterpriseName} (raio de ${preview.nearest.radiusM} m).`
        : "Não está em nenhuma obra com picagem por localização.";
    return (
      <section style={card}>
        <Alert type="warning" showIcon message={message} />
        {retryButton}
        {qrButton}
      </section>
    );
  }

  if (!chosen) {
    return (
      <section style={card}>
        <span className="ind-card-meta" style={{ margin: 0 }}>Em que obra está?</span>
        {preview.candidates.map((candidate) => (
          <Button
            key={candidate.enterpriseId}
            size="large"
            block
            icon={<EnvironmentOutlined />}
            onClick={() => setChosen(candidate)}
            style={{ height: 56, justifyContent: "flex-start" }}
          >
            {candidate.enterpriseName} — a {formatDistance(candidate.distanceM)}
          </Button>
        ))}
      </section>
    );
  }

  return (
    <section style={card}>
      <div>
        <span className="ind-card-meta" style={{ margin: 0 }}>Obra</span>
        <div style={{ fontFamily: "var(--ind-font-heading)", fontSize: 26, lineHeight: 1.1 }}>
          {chosen.enterpriseName}
        </div>
        <span className="ind-card-meta" style={{ margin: 0 }}>a {formatDistance(chosen.distanceM)}</span>
      </div>
      {problem && <Alert type="warning" showIcon message={problem} />}
      <Button
        type="primary"
        size="large"
        block
        loading={saving}
        icon={direction === "IN" ? <LoginOutlined /> : <LogoutOutlined />}
        onClick={() => void confirm()}
        style={{ height: 64, fontSize: 20 }}
      >
        Picar {DIRECTION_LABEL[direction].toUpperCase()}
      </Button>
      {preview.candidates.length > 1 && (
        <Button type="link" onClick={() => setChosen(null)}>
          Escolher outra obra
        </Button>
      )}
      <p className="ind-card-meta" style={{ margin: 0, textAlign: "center" }}>
        Fica registada a hora de agora e a posição deste momento.
      </p>
    </section>
  );
}
