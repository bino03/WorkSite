import { useCallback, useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Alert, Button, InputNumber, Slider, Spin, Switch, Tooltip, Typography } from "antd";
import { EnvironmentOutlined, QrcodeOutlined, SaveOutlined } from "@ant-design/icons";
import BlueprintCard from "@/components/common/BlueprintCard";
import { IND } from "@/config/entityColors";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { getClockSettings, updateClockSettings } from "@/services/clockService";
import type { ClockSettings } from "@/services/clockService";
import { hasGoogleMapsKey, loadGoogleMaps } from "@/utils/googleMaps";
import { ClockQrCard } from "./ClockQrCard";
import { ClockSettingsSchema, GPS_RADIUS_MAX, GPS_RADIUS_MIN } from "./clockSettingsSchema";
import type { ClockSettingsForm } from "./clockSettingsSchema";

const { Text } = Typography;

interface Center {
  lat: number;
  lng: number;
}

interface Props {
  enterpriseId: string;
  /** As coordenadas da obra (passo Localização) — o centro do raio. null = a obra não as tem. */
  center: Center | null;
}

const ONLY_ONE_ON = "Pelo menos um método tem de ficar ligado";

/**
 * O passo "Picagem" do drawer da obra (só ADMIN): que métodos a obra aceita, o raio da
 * localização, e o QR por baixo enquanto o QR estiver ligado. O centro do raio é a
 * localização da obra — não há um ponto à parte para divergir dela.
 */
export function ClockSettingsCard({ enterpriseId, center }: Props) {
  const [saved, setSaved] = useState<ClockSettings | null>(null);
  const [saving, setSaving] = useState(false);

  const form = useForm<ClockSettingsForm>({
    resolver: zodResolver(ClockSettingsSchema),
    defaultValues: { qrEnabled: true, gpsEnabled: false, gpsRadiusM: 100 },
  });
  const { control, handleSubmit, reset, formState } = form;
  const [qrEnabled, gpsEnabled, gpsRadiusM] = useWatch({ control, name: ["qrEnabled", "gpsEnabled", "gpsRadiusM"] });

  const apply = useCallback(
    (settings: ClockSettings) => {
      setSaved(settings);
      reset({ qrEnabled: settings.qrEnabled, gpsEnabled: settings.gpsEnabled, gpsRadiusM: settings.gpsRadiusM });
    },
    [reset],
  );

  useEffect(() => {
    let cancelled = false;
    getClockSettings(enterpriseId)
      .then((settings) => !cancelled && apply(settings))
      .catch(ErrorHandler.handle);
    return () => {
      cancelled = true;
    };
  }, [enterpriseId, apply]);

  const onSubmit = async (values: ClockSettingsForm) => {
    setSaving(true);
    try {
      apply(await updateClockSettings(enterpriseId, values));
      notificationService.success("Métodos de picagem gravados");
    } catch (error) {
      ErrorHandler.handle(error);
    } finally {
      setSaving(false);
    }
  };

  if (!saved) {
    return (
      <BlueprintCard kicker="Picagem" style={{ padding: "13.6px" }}>
        <div style={{ textAlign: "center", padding: "var(--ind-space-8)" }}>
          <Spin />
        </div>
      </BlueprintCard>
    );
  }

  // Liga-se só com coordenadas; já ligado, deixa-se desligar mesmo sem elas.
  const gpsLocked = !saved.hasCoordinates && !gpsEnabled;

  return (
    <div style={{ display: "flex", flexDirection: "column", gap: "var(--ind-space-4)" }}>
      <BlueprintCard kicker="Picagem" style={{ padding: "13.6px", gap: "10.2px" }}>
        <Text type="secondary">
          Como os funcionários picam o ponto nesta obra. Com os dois ligados, quem pica escolhe no telemóvel.
        </Text>

        <MethodRow
          icon={<QrcodeOutlined />}
          label="QR da obra"
          hint="Lê o QR afixado na obra com a câmara do telemóvel."
        >
          <Controller
            control={control}
            name="qrEnabled"
            render={({ field }) => (
              <Tooltip title={qrEnabled && !gpsEnabled ? ONLY_ONE_ON : undefined}>
                <Switch checked={field.value} onChange={field.onChange} disabled={qrEnabled && !gpsEnabled} />
              </Tooltip>
            )}
          />
        </MethodRow>

        <MethodRow
          icon={<EnvironmentOutlined />}
          label="Localização"
          hint={
            gpsLocked
              ? "Defina a localização no mapa no passo Localização."
              : "O telemóvel dá a posição e a picagem só conta dentro do raio da obra."
          }
        >
          <Controller
            control={control}
            name="gpsEnabled"
            render={({ field }) => (
              <Tooltip title={gpsEnabled && !qrEnabled ? ONLY_ONE_ON : undefined}>
                <Switch
                  checked={field.value}
                  onChange={field.onChange}
                  disabled={gpsLocked || (gpsEnabled && !qrEnabled)}
                />
              </Tooltip>
            )}
          />
        </MethodRow>

        {saved.gpsEnabled && !saved.hasCoordinates && (
          <Alert
            type="warning"
            showIcon
            message="Sem coordenadas — ninguém consegue picar por localização nesta obra"
            description="Defina a localização no mapa no passo Localização, ou desligue a picagem por localização."
          />
        )}

        {gpsEnabled && (
          <div style={{ display: "flex", flexDirection: "column", gap: "var(--ind-space-2)" }}>
            <Text strong>Raio à volta da obra</Text>
            <Controller
              control={control}
              name="gpsRadiusM"
              render={({ field, fieldState }) => (
                <>
                  <div style={{ display: "flex", alignItems: "center", gap: "var(--ind-space-4)" }}>
                    <Slider
                      style={{ flex: 1 }}
                      min={GPS_RADIUS_MIN}
                      max={GPS_RADIUS_MAX}
                      step={5}
                      value={field.value}
                      onChange={field.onChange}
                    />
                    <InputNumber
                      min={GPS_RADIUS_MIN}
                      max={GPS_RADIUS_MAX}
                      step={5}
                      precision={0}
                      addonAfter="m"
                      value={field.value}
                      onChange={(value) => field.onChange(value ?? undefined)}
                      status={fieldState.error ? "error" : undefined}
                      style={{ width: 120 }}
                    />
                  </div>
                  {fieldState.error && <Text type="danger">{fieldState.error.message}</Text>}
                </>
              )}
            />
            {center && <RadiusMap center={center} radiusM={gpsRadiusM} />}
          </div>
        )}

        {formState.errors.qrEnabled && <Text type="danger">{formState.errors.qrEnabled.message}</Text>}

        <div>
          <Button
            type="primary"
            icon={<SaveOutlined />}
            loading={saving}
            disabled={!formState.isDirty}
            onClick={() => void handleSubmit(onSubmit)()}
          >
            Gravar
          </Button>
        </div>
      </BlueprintCard>

      {saved.qrEnabled ? (
        <ClockQrCard enterpriseId={enterpriseId} />
      ) : (
        <Text type="secondary">O QR está desligado nesta obra; o código mantém-se para quando voltar a ligar.</Text>
      )}
    </div>
  );
}

function MethodRow({
  icon,
  label,
  hint,
  children,
}: {
  icon: ReactNode;
  label: string;
  hint: string;
  children: ReactNode;
}) {
  return (
    <div style={{ display: "flex", alignItems: "center", gap: "var(--ind-space-4)" }}>
      <span style={{ color: "var(--ind-color-accent)", fontSize: 18 }}>{icon}</span>
      <div style={{ flex: 1 }}>
        <div style={{ fontSize: 14 }}>{label}</div>
        <Text type="secondary" style={{ fontSize: 12 }}>
          {hint}
        </Text>
      </div>
      {children}
    </div>
  );
}

/** O pouco do Google Maps que se usa aqui (o projeto não tem @types/google.maps). */
interface MapsCircle {
  setRadius(radius: number): void;
  getBounds(): unknown;
}
interface MapsMap {
  fitBounds(bounds: unknown): void;
}

/**
 * O círculo do raio sobre o mapa, a acompanhar o slider. Sem chave do Maps mostra as
 * coordenadas e o raio em texto — a configuração grava-se na mesma.
 */
function RadiusMap({ center, radiusM }: { center: Center; radiusM: number }) {
  const mapRef = useRef<HTMLDivElement>(null);
  const circleRef = useRef<MapsCircle | null>(null);
  const mapInstanceRef = useRef<MapsMap | null>(null);
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<string | null>(hasGoogleMapsKey() ? null : "sem chave");

  useEffect(() => {
    if (error) return;
    loadGoogleMaps()
      .then(() => setReady(true))
      .catch((loadError: Error) => setError(loadError.message));
  }, [error]);

  useEffect(() => {
    if (!ready || !mapRef.current || mapInstanceRef.current) return;
    const maps = window.google.maps;
    const map = new maps.Map(mapRef.current, {
      center,
      zoom: 16,
      streetViewControl: false,
      fullscreenControl: false,
      mapTypeControl: true,
      gestureHandling: "greedy",
    });
    new maps.Marker({ position: center, map });
    circleRef.current = new maps.Circle({
      map,
      center,
      radius: radiusM,
      strokeColor: IND.accent, // o Maps não lê variáveis CSS
      strokeWeight: 2,
      fillColor: IND.accent,
      fillOpacity: 0.15,
      clickable: false,
    });
    mapInstanceRef.current = map;
    // eslint-disable-next-line react-hooks/exhaustive-deps -- o mapa cria-se uma vez; o raio segue no efeito abaixo
  }, [ready]);

  useEffect(() => {
    if (!circleRef.current || !mapInstanceRef.current) return;
    circleRef.current.setRadius(radiusM);
    mapInstanceRef.current.fitBounds(circleRef.current.getBounds());
  }, [radiusM, ready]);

  if (error) {
    return (
      <div className="ind-hatch" style={{ padding: "var(--ind-space-4)", fontSize: 13 }}>
        Centro: {center.lat.toFixed(6)}, {center.lng.toFixed(6)} · raio de {radiusM} m
        <div style={{ fontSize: 12, opacity: 0.7, marginTop: 4 }}>
          {error === "sem chave"
            ? "O mapa precisa da chave do Google Maps (VITE_GOOGLE_MAPS_API_KEY). A configuração grava-se na mesma."
            : `Não foi possível carregar o mapa: ${error}`}
        </div>
      </div>
    );
  }

  return (
    <div style={{ position: "relative", border: "1px solid var(--ind-color-divider)" }}>
      <div ref={mapRef} style={{ width: "100%", height: 260 }} />
      {!ready && (
        <div
          style={{
            position: "absolute",
            inset: 0,
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            background: "var(--ind-color-surface)",
          }}
        >
          <span style={{ fontSize: 13, opacity: 0.7 }}>A carregar mapa…</span>
        </div>
      )}
    </div>
  );
}
