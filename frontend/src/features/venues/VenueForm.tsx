import { useForm, Controller } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Autocomplete, Box, Stack, TextField } from "@mui/material";

import { venueSchema } from "./venueSchema";
import type { VenueFormValues } from "./venueSchema";
import type { VenueResponse } from "./venueApi";

const timeZones = Intl.supportedValuesOf("timeZone");

interface VenueFormProps {
  venue?: VenueResponse;
  onSuccess: () => void;
  onCancel: () => void;
}

export default function VenueForm({
  venue,
  onSuccess,
  onCancel,
}: VenueFormProps) {
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<VenueFormValues>({
    resolver: zodResolver(venueSchema),
    defaultValues: {
      name: venue?.name ?? "",
      address: venue?.address ?? "",
      timeZone: venue?.timeZone ?? "",
    },
  });

  const { ref: nameRef, ...nameField } = register("name");
  const { ref: addressRef, ...addressField } = register("address");

  return (
    <Box component="form" noValidate>
      <Stack spacing={2}>
        <TextField
          label="Venue name"
          fullWidth
          required
          {...nameField}
          inputRef={nameRef}
          error={Boolean(errors.name)}
          helperText={errors.name?.message}
        />

        <TextField
          label="Address"
          fullWidth
          {...addressField}
          inputRef={addressRef}
          error={Boolean(errors.address)}
          helperText={errors.address?.message}
        />

        <Controller
          name="timeZone"
          control={control}
          render={({ field }) => (
            <Autocomplete
              options={timeZones}
              value={field.value || null}
              onChange={(_, newValue) =>  field.onChange(newValue ?? "")}
              onBlur={field.onBlur}
              renderInput={(params) => (
                <TextField
                  {...params}
                  inputRef={field.ref}
                  label="Time zone"
                  required
                  error={Boolean(errors.timeZone)}
                  helperText={errors.timeZone?.message}
                />
              )}
            />
          )}
        />
      </Stack>
    </Box>
  );
}
