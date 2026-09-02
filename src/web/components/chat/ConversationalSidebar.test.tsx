import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { ConversationalSidebar } from "./ConversationalSidebar";

vi.mock("react-i18next", () => ({
  useTranslation: () => ({ t: (key: string) => key }),
}));

describe("ConversationalSidebar", () => {
  it("renders track actions only when it receives an action handler", () => {
    const message = {
      sender: "mave",
      text: "Your track is ready",
      trackId: "track-1",
    };

    const { rerender } = render(
      <ConversationalSidebar
        messages={[message]}
        thinkingText={null}
        showToast={vi.fn()}
      />,
    );

    expect(screen.queryByText("favorite_border")).not.toBeInTheDocument();
    expect(screen.queryByText("bookmark_border")).not.toBeInTheDocument();

    rerender(
      <ConversationalSidebar
        messages={[message]}
        thinkingText={null}
        showToast={vi.fn()}
        handleAction={vi.fn()}
      />,
    );

    expect(screen.getByText("favorite_border")).toBeInTheDocument();
    expect(screen.getByText("bookmark_border")).toBeInTheDocument();
  });
});
