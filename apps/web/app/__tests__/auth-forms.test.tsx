import React from "react";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import LoginPage from "../login/page";
import SignupPage from "../signup/page";

const pushMock = vi.fn();
const loginMock = vi.fn();
const registerMock = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
  useSearchParams: () => new URLSearchParams(),
}));

vi.mock("@/components/auth/AuthProvider", () => ({
  useAuth: () => ({
    user: null,
    isLoading: false,
    isAuthenticated: false,
    login: loginMock,
    register: registerMock,
    logout: vi.fn(),
    logoutAll: vi.fn(),
    loginWithGoogleCode: vi.fn(),
    updateProfile: vi.fn(),
    refreshUser: vi.fn(),
  }),
}));

describe("Auth Forms", () => {
  beforeEach(() => {
    pushMock.mockReset();
    loginMock.mockReset();
    registerMock.mockReset();
  });

  it("validates login email and submits valid credentials", async () => {
    loginMock.mockResolvedValueOnce({ id: "u1", username: "alice" });
    const user = userEvent.setup();
    render(<LoginPage />);

    await user.type(screen.getByLabelText(/email/i), "not-an-email");
    await user.click(screen.getByRole("button", { name: /^sign in$/i }));

    expect(await screen.findByText(/enter a valid email/i)).toBeInTheDocument();
    expect(loginMock).not.toHaveBeenCalled();

    await user.clear(screen.getByLabelText(/email/i));
    await user.type(screen.getByLabelText(/email/i), "alice@example.com");
    await user.type(screen.getByLabelText(/password/i), "StrongPass99!");
    await user.click(screen.getByRole("button", { name: /^sign in$/i }));

    await waitFor(() => {
      expect(loginMock).toHaveBeenCalledWith("alice@example.com", "StrongPass99!");
      expect(pushMock).toHaveBeenCalledWith("/");
    });
  });

  it("validates signup password mismatch and renders generic confirmation", async () => {
    registerMock.mockResolvedValueOnce(
      "If this email is not already registered, a verification link has been sent."
    );
    const user = userEvent.setup();
    render(<SignupPage />);

    await user.type(screen.getByLabelText(/^email$/i), "new@example.com");
    await user.type(screen.getByLabelText(/^password$/i), "StrongPass99!");
    await user.type(screen.getByLabelText(/confirm password/i), "DifferentPass99!");
    await user.click(screen.getByRole("button", { name: /sign up/i }));

    expect(await screen.findByText(/passwords do not match/i)).toBeInTheDocument();
    expect(registerMock).not.toHaveBeenCalled();

    await user.clear(screen.getByLabelText(/confirm password/i));
    await user.type(screen.getByLabelText(/confirm password/i), "StrongPass99!");
    await user.click(screen.getByRole("button", { name: /sign up/i }));

    expect(await screen.findByText(/verification link has been sent/i)).toBeInTheDocument();
  });
});
