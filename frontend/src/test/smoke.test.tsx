import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";

describe("Finova frontend test environment", () => {
  it("renders a React component successfully", () => {
    render(<h1>Finova Digital Banking</h1>);

    expect(
      screen.getByRole("heading", {
        name: "Finova Digital Banking",
      }),
    ).toBeInTheDocument();
  });
});
