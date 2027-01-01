import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { expect, test, vi } from "vitest";

import VenueForm from "./VenueForm";
import type { VenueResponse } from "./venueApi";

const central: VenueResponse = {
  id: 7,
  name: "Central",
  address: "Main St 1",
  timeZone: "Europe/Kyiv",
  createdAt: "2027-01-01T10:00:00Z",
};

function renderForm(venue?: VenueResponse) {
  const onSuccess = vi.fn();
  const onCancel = vi.fn();

  render(
    <QueryClientProvider client={new QueryClient()}>
      <VenueForm venue={venue} onSuccess={onSuccess} onCancel={onCancel} />
    </QueryClientProvider>,
  );

  return { onSuccess, onCancel, user: userEvent.setup() };
}

function stubResponse(status: number, body: unknown) {
  const fetchMock = vi.fn<typeof fetch>(async () => Response.json(body, { status }));
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

const save = () => screen.getByRole("button", { name: "Save venue" });
const sentBody = (fetchMock: ReturnType<typeof stubResponse>) =>
  JSON.parse(String(fetchMock.mock.calls[0][1]?.body));

test("creates a venue, sending a blank address as null", async () => {
  const fetchMock = stubResponse(201, central);
  const { user, onSuccess } = renderForm();

  await user.type(screen.getByRole("textbox", { name: /venue name/i }), " Central ");
  await user.type(screen.getByRole("combobox", { name: /time zone/i }), "Kyiv");
  await user.click(await screen.findByRole("option", { name: "Europe/Kyiv" }));
  await user.click(save());

  await waitFor(() => expect(onSuccess).toHaveBeenCalledOnce());
  expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/venues$/);
  expect(fetchMock.mock.calls[0][1]?.method).toBe("POST");
  expect(sentBody(fetchMock)).toEqual({
    name: "Central",
    address: null,
    timeZone: "Europe/Kyiv",
  });
});

test("updates an existing venue", async () => {
  const fetchMock = stubResponse(200, central);
  const { user, onSuccess } = renderForm(central);

  const name = screen.getByRole("textbox", { name: /venue name/i });
  await user.clear(name);
  await user.type(name, "Downtown");
  await user.click(save());

  await waitFor(() => expect(onSuccess).toHaveBeenCalledOnce());
  expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/venues\/7$/);
  expect(fetchMock.mock.calls[0][1]?.method).toBe("PUT");
  expect(sentBody(fetchMock)).toEqual({
    name: "Downtown",
    address: "Main St 1",
    timeZone: "Europe/Kyiv",
  });
});

test("does not send a form without required fields", async () => {
  const fetchMock = stubResponse(201, central);
  const { user } = renderForm();

  await user.click(save());

  expect(await screen.findAllByText("This field is required")).toHaveLength(2);
  expect(fetchMock).not.toHaveBeenCalled();
});

test("shows a taken name next to the name field", async () => {
  stubResponse(409, { detail: "Venue with name Central already exists" });
  const { user, onSuccess } = renderForm(central);

  await user.click(save());

  await waitFor(() =>
    expect(screen.getByRole("textbox", { name: /venue name/i }))
      .toHaveAccessibleDescription("A venue with this name already exists"),
  );
  expect(onSuccess).not.toHaveBeenCalled();
});

test("shows a server validation error next to its field", async () => {
  stubResponse(400, {
    detail: "Validation failed",
    errors: { timeZone: "unknown time zone" },
  });
  const { user } = renderForm(central);

  await user.click(save());

  await waitFor(() =>
    expect(screen.getByRole("combobox", { name: /time zone/i }))
      .toHaveAccessibleDescription("unknown time zone"),
  );
});

test("shows a general error when the server is unreachable", async () => {
  vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));
  const { user } = renderForm(central);

  await user.click(save());

  expect(await screen.findByRole("alert"))
    .toHaveTextContent("Something went wrong. Please try again.");
});

test("cancels without saving", async () => {
  const fetchMock = stubResponse(200, central);
  const { user, onCancel } = renderForm(central);

  await user.click(screen.getByRole("button", { name: "Cancel" }));

  expect(onCancel).toHaveBeenCalledOnce();
  expect(fetchMock).not.toHaveBeenCalled();
});
