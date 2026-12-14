import { render, screen } from "@testing-library/react";
import App from "./App";

test("the public walkthrough provides a sign-in route", () => {
  render(<App />);
  expect(screen.getByRole("link", { name: /sign in to the demo/i })).toHaveAttribute("href", "/login");
});

test("an unsigned visitor cannot open the manual batch form", () => {
  window.history.pushState({}, "", "/payments/manual");
  render(<App />);
  expect(window.location.pathname).toBe("/");
});
