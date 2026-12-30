import { expect, test, type Page } from "@playwright/test";

/** The whole promise of the product: a seat given up reaches the next person by itself. */
test("a cancelled seat reaches the next person in line without the organizer doing anything", async ({ browser }) => {
  const title = `Sold out ${Date.now()}`;
  const organizer = await (await browser.newContext()).newPage();
  await organizer.goto("/organizer");
  await organizer.getByLabel("Password").fill(process.env.ORGANIZER_PASSWORD ?? "local-organizer");
  await organizer.getByRole("button", { name: "Sign in" }).click();
  await organizer.getByLabel("Title").fill(title);
  await organizer.getByLabel("Location").fill("Room 1");
  await organizer.getByLabel("Starts").fill("2099-01-01T18:00");
  await organizer.getByLabel("Seats").fill("1");
  await organizer.getByRole("button", { name: "Create event" }).click();
  await expect(organizer.getByRole("heading", { name: title })).toBeVisible();
  const eventUrl = organizer.url().replace("/organizer", "");

  const ana = await (await browser.newContext()).newPage();
  await register(ana, eventUrl, "Ana");
  await expect(ana.getByRole("heading", { name: "You have a seat" })).toBeVisible();

  const bo = await (await browser.newContext()).newPage();
  await register(bo, eventUrl, "Bo");
  await expect(bo.getByRole("heading", { name: "You are next in line" })).toBeVisible();

  await ana.getByRole("button", { name: "Give up my seat" }).click();
  await ana.getByRole("button", { name: "Give up my seat" }).click();
  await expect(ana.getByRole("heading", { name: "Your registration is cancelled" })).toBeVisible();

  // Nobody reloads Bo's page or the organizer's.
  await bo.getByRole("button", { name: "Claim my seat" }).click();
  await expect(bo.getByRole("heading", { name: "You have a seat" })).toBeVisible();
  const download = bo.waitForEvent("download");
  await bo.getByRole("link", { name: "Add to calendar" }).click();
  expect((await download).suggestedFilename()).toBe("event.ics");
  await expect(organizer.getByText("Bo claimed their seat")).toBeVisible();

  await organizer.getByRole("button", { name: "Check in" }).click();
  await expect(bo.getByRole("heading", { name: "You are checked in" })).toBeVisible();
});

async function register(page: Page, url: string, name: string) {
  await page.goto(url);
  await page.getByLabel("Name").fill(name);
  await page.getByLabel("Email").fill(`${name.toLowerCase()}@example.com`);
  await page.getByRole("button", { name: /Save my seat|Join the waitlist/ }).click();
}
