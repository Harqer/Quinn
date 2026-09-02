import { describe, expect, it, vi } from "vitest";

import { AndroidCommunity } from "./android-community";
import { SecurityHub } from "./security-hub";

async function renderComponent<T extends HTMLElement>(component: T): Promise<T> {
  document.body.append(component);
  await (component as T & { updateComplete: Promise<boolean> }).updateComplete;
  return component;
}

describe("AndroidCommunity", () => {
  it("renders an unavailable state when no live data is supplied", async () => {
    const component = await renderComponent(new AndroidCommunity());

    expect(component.shadowRoot?.querySelector(".metric-mini-val")?.textContent).toBe("Unavailable");
    expect(component.shadowRoot?.textContent).toContain("Live chat unavailable.");
    expect(component.shadowRoot?.querySelector(".skeleton-loader")).toBeNull();

    component.remove();
  });
});

describe("SecurityHub", () => {
  const alert = {
    alertId: "alert-1",
    packageName: "example-package",
    ecosystem: "npm",
    summary: "Example advisory",
    timestamp: "2026-09-01",
    description: "An example security advisory.",
  };

  it("omits Copy when the remediation command is unavailable", async () => {
    const component = new SecurityHub();
    component.securityAlerts = [alert];
    component.expandedAlertId = alert.alertId;
    await renderComponent(component);

    expect(component.shadowRoot?.querySelector(".copy-command-btn")).toBeNull();

    component.remove();
  });

  it("announces command copy only after clipboard success and surfaces clipboard failures", async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, "clipboard", {
      configurable: true,
      value: { writeText },
    });

    const component = new SecurityHub();
    component.securityAlerts = [{ ...alert, upgradePlan: { command: "npm update" } }];
    component.expandedAlertId = alert.alertId;
    const copied = vi.fn();
    const errors: string[] = [];
    component.addEventListener("command-copied", copied);
    component.addEventListener("error", (event) => {
      errors.push((event as unknown as CustomEvent<string>).detail);
    });
    await renderComponent(component);

    (component.shadowRoot?.querySelector(".copy-command-btn") as HTMLButtonElement).click();
    await vi.waitFor(() => expect(copied).toHaveBeenCalledTimes(1));
    expect(writeText).toHaveBeenCalledWith("npm update");

    writeText.mockRejectedValueOnce(new Error("clipboard denied"));
    (component.shadowRoot?.querySelector(".copy-command-btn") as HTMLButtonElement).click();
    await vi.waitFor(() => expect(errors).toEqual(["Unable to copy shell command."]));
    expect(copied).toHaveBeenCalledTimes(1);

    component.remove();
  });
});
