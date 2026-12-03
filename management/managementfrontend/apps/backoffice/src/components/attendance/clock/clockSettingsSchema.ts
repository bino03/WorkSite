import { z } from "zod";

/** Os limites são os do `ClockSettingsUpdateDTO` e do check da V57. */
export const GPS_RADIUS_MIN = 25;
export const GPS_RADIUS_MAX = 1000;

export const ClockSettingsSchema = z
  .object({
    qrEnabled: z.boolean(),
    gpsEnabled: z.boolean(),
    gpsRadiusM: z
      .number({ error: "Indique o raio em metros" })
      .int("O raio é em metros inteiros")
      .min(GPS_RADIUS_MIN, `O raio mínimo é ${GPS_RADIUS_MIN} m`)
      .max(GPS_RADIUS_MAX, `O raio máximo é ${GPS_RADIUS_MAX} m`),
  })
  .refine((values) => values.qrEnabled || values.gpsEnabled, {
    message: "A obra tem de aceitar pelo menos um método de picagem",
    path: ["qrEnabled"],
  });

export type ClockSettingsForm = z.infer<typeof ClockSettingsSchema>;
