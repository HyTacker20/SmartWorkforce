import { useForm, Controller } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  Autocomplete,
  Box,
  Stack,
  TextField,
  Button,
  Alert,
} from "@mui/material";

import { ApiError } from "../../api/client";

import { venueSchema } from "./venueSchema";
import type { VenueFormValues } from "./venueSchema";
import type { VenueResponse } from "./venueApi";

import { useCreateVenue, useUpdateVenue } from "./venueQueries";

const timeZones = Intl.supportedValuesOf("timeZone").map(
  (zone) => zone === "Europe/Kiev" ? "Europe/Kyiv" : zone
);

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
    setError,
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

  const createVenueMutation = useCreateVenue();
  const updateVenueMutation = useUpdateVenue();

  const handleApiError = (error: Error) => {
    if (error instanceof ApiError) {
      if (error.status === 409) {
        setError("name", {
          type: "server",
          message: "A venue with this name already exists",
        });

        return;
      }

      if (error.status === 400 && error.errors) {
        let hasFieldErrors = false;

        for (const [field, message] of Object.entries(error.errors)) {
          if (field === "name" || field === "address" || field === "timeZone") {
            setError(field, {
              type: "server",
              message,
            });

            hasFieldErrors = true;
          }
        }

        if (hasFieldErrors) {
          return;
        }
      }
    }

    setError("root", {
      type: "server",
      message: "Something went wrong. Please try again.",
    });
  };

  const onSubmit = (data: VenueFormValues) => {
    if (!venue) {
      createVenueMutation.mutate(data, { onSuccess, onError: handleApiError });
    } else {
      if (venue.id === undefined) {
        setError("root", {
          type: "manual",
          message: "Venue ID is missing.",
        });

        return;
      }

      updateVenueMutation.mutate(
        { id: venue.id, body: data },
        { onSuccess, onError: handleApiError },
      );
    }
  };

  const isPending =
    createVenueMutation.isPending || updateVenueMutation.isPending;

  return (
    <Box component="form" noValidate onSubmit={handleSubmit(onSubmit)}>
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
              onChange={(_, newValue) => field.onChange(newValue ?? "")}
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

        {errors.root?.message && (
          <Alert severity="error">{errors.root.message}</Alert>
        )}

        <Stack direction="row" spacing={2} sx={{ justifyContent: "flex-end" }}>
          <Button
            variant="outlined"
            type="button"
            onClick={onCancel}
            disabled={isPending}
          >
            Cancel
          </Button>

          <Button
            variant="contained"
            disableElevation
            type="submit"
            disabled={isPending}
          >
            Save venue
          </Button>
        </Stack>
      </Stack>
    </Box>
  );
}
