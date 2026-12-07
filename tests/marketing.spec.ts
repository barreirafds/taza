import { expect, test } from "@playwright/test"

test("marketing site states the offer without invented proof", async ({ page }) => {
  await page.goto("/")
  await expect(page.getByRole("heading", { name: "The future of loyalty." })).toBeVisible()
  await expect(page.getByText("Not a live merchant")).toBeVisible()
  await expect(page.getByText(/testimonial/i)).toHaveCount(0)

  await page.getByRole("button", { name: "Add a sample stamp" }).click()
  await expect(page.getByText("4 of 10")).toBeVisible()

  await page.goto("/pricing")
  await expect(page.getByText("14,99 €").first()).toBeVisible()
  const result = page.getByText("Estimated extra contribution per month:")
  await expect(result).toContainText("1.440,00")
  await page.getByLabel("Customers").fill("10")
  await expect(result).toContainText("72,00")

  await page.goto("/features")
  await expect(page.getByText("Coming soon").first()).toBeVisible()
})
