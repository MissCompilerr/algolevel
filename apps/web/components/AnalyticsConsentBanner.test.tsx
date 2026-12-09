import React from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import { AnalyticsConsentBanner } from "./AnalyticsConsentBanner";
import { getAnalyticsConsent } from "@/lib/analytics-queue";

describe("AnalyticsConsentBanner", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it("records declined consent and hides banner", () => {
    render(<AnalyticsConsentBanner />);
    const decline = screen.getByRole("button", { name: "Decline" });
    fireEvent.click(decline);
    expect(getAnalyticsConsent()).toBe("declined");
    expect(screen.queryByRole("region", { name: "Analytics consent" })).toBeNull();
  });
});
