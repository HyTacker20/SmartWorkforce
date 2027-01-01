import { z } from "zod";

export const venueSchema = z.object({
  name: z.string().trim().min(1, "This field is required").max(150, 'Maximum 150 characters'),
  address: z.string().trim().max(300, 'Maximum 300 characters').transform((value) => value || null),
  timeZone: z.string().trim().min(1, "This field is required"),
});

export type VenueFormValues = z.input<typeof venueSchema>;
export type VenueFormResult = z.output<typeof venueSchema>;
