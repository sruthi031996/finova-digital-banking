import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AxiosError } from "axios";
import { AuthContext, type Session } from "@/features/auth/session";
import { AuthProvider } from "@/features/auth/AuthProvider";
import { useAuth } from "@/features/auth/session";
import { loginSchema, registerSchema } from "@/features/auth/schemas";
import { LoginPage } from "@/pages/auth/LoginPage";
import { DashboardLayout } from "@/layouts/DashboardLayout";
import { DashboardPage } from "@/pages/customer/DashboardPage";
import { TransactionsPage } from "@/pages/customer/TransactionsPage";
import { StatementsPage } from "@/pages/customer/StatementsPage";
import { ProfilePage } from "@/pages/ProfilePage";
import { getAccounts, type Account } from "@/features/accounts/accounts-api";
import { moveMoney } from "@/features/transactions/transactions-api";
import { getStatement } from "@/features/statements/statements-api";
import { getProfile, changePassword } from "@/features/auth/profile-api";
import { login } from "@/features/auth/auth-api";
import { api } from "@/api/client";
import type { ReactNode } from "react";

vi.mock("@/features/accounts/accounts-api");
vi.mock("@/features/transactions/transactions-api");
vi.mock("@/features/statements/statements-api");
vi.mock("@/features/auth/profile-api");
vi.mock("@/features/auth/auth-api");

const session: Session = {
  accessToken: "test-access",
  refreshToken: "test-refresh",
  tokenType: "Bearer",
  expiresIn: 900,
  user: {
    id: "user-1",
    customerId: "customer-1",
    email: "customer@example.com",
    roles: ["CUSTOMER"],
    enabled: true,
    createdAt: "2026-01-01T00:00:00Z",
  },
};
const account: Account = {
  id: "account-1",
  customerId: "customer-1",
  accountNumber: "100000000001",
  accountType: "CHECKING",
  balance: 500,
  currency: "USD",
  status: "ACTIVE",
  updatedAt: "2026-01-01T00:00:00Z",
};
const signIn = vi.fn();
const signOut = vi.fn(async () => {});
function mount(node: ReactNode, current: Session | null = session, path = "/") {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 } },
  });
  return render(
    <QueryClientProvider client={client}>
      <AuthContext.Provider value={{ session: current, signIn, signOut }}>
        <MemoryRouter initialEntries={[path]}>{node}</MemoryRouter>
      </AuthContext.Provider>
    </QueryClientProvider>,
  );
}
const registration = {
  firstName: "Test",
  lastName: "Customer",
  email: "test@example.com",
  phoneNumber: "+14695550123",
  dateOfBirth: "1990-01-01",
  password: "TestPassword123!",
  confirmPassword: "TestPassword123!",
};
beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(getAccounts).mockResolvedValue({
    content: [account],
    totalElements: 1,
    totalPages: 1,
    last: true,
  });
  vi.mocked(getProfile).mockResolvedValue({
    user: session.user,
    customer: null,
  });
});

describe("Authentication validation", () => {
  it("accepts valid login", () =>
    expect(
      loginSchema.safeParse({
        email: registration.email,
        password: registration.password,
      }).success,
    ).toBe(true));
  it("rejects invalid email", () =>
    expect(
      loginSchema.safeParse({ email: "invalid", password: "test" }).success,
    ).toBe(false));
  it("rejects empty password", () =>
    expect(
      loginSchema.safeParse({ email: registration.email, password: "" })
        .success,
    ).toBe(false));
  it("rejects passwords exceeding 72 UTF-8 bytes", () =>
    expect(
      loginSchema.safeParse({
        email: registration.email,
        password: "é".repeat(37),
      }).success,
    ).toBe(false));
  it("accepts valid registration", () =>
    expect(registerSchema.safeParse(registration).success).toBe(true));
  it.each([
    { phoneNumber: "123" },
    { dateOfBirth: "2020-01-01" },
    { dateOfBirth: "1990-02-30" },
    { password: "short", confirmPassword: "short" },
    { confirmPassword: "different" },
  ])("rejects invalid registration %j", (change) =>
    expect(
      registerSchema.safeParse({ ...registration, ...change }).success,
    ).toBe(false),
  );
});

describe("Login and session", () => {
  it("shows validation errors without calling login", async () => {
    mount(<LoginPage />, null);
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(
      await screen.findByText("Enter a valid email address"),
    ).toBeInTheDocument();
    expect(login).not.toHaveBeenCalled();
  });
  it("toggles password visibility", async () => {
    mount(<LoginPage />, null);
    await userEvent.click(
      screen.getByRole("button", { name: "Show password" }),
    );
    expect(screen.getByLabelText("Password")).toHaveAttribute("type", "text");
    await userEvent.click(
      screen.getByRole("button", { name: "Hide password" }),
    );
    expect(screen.getByLabelText("Password")).toHaveAttribute(
      "type",
      "password",
    );
  });
  it("signs in and navigates to dashboard", async () => {
    vi.mocked(login).mockResolvedValue(session);
    mount(
      <Routes>
        <Route path="/" element={<LoginPage />} />
        <Route path="/dashboard" element={<h1>Dashboard destination</h1>} />
      </Routes>,
      null,
    );
    const user = userEvent.setup();
    await user.type(screen.getByLabelText("Email address"), registration.email);
    await user.type(screen.getByLabelText("Password"), registration.password);
    await user.click(screen.getByRole("button", { name: "Sign in" }));
    expect(
      await screen.findByText("Dashboard destination"),
    ).toBeInTheDocument();
    expect(signIn).toHaveBeenCalledWith(session);
  });
  it("clears the real provider session on logout", async () => {
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: {} });
    function Probe() {
      const auth = useAuth();
      return (
        <>
          <p>{auth.session ? "Signed in" : "Signed out"}</p>
          <button onClick={() => auth.signIn(session)}>Start session</button>
          <button onClick={() => void auth.signOut()}>End session</button>
        </>
      );
    }
    render(
      <QueryClientProvider client={new QueryClient()}>
        <AuthProvider>
          <Probe />
        </AuthProvider>
      </QueryClientProvider>,
    );
    await userEvent.click(screen.getByText("Start session"));
    expect(screen.getByText("Signed in")).toBeInTheDocument();
    await userEvent.click(screen.getByText("End session"));
    expect(screen.getByText("Signed out")).toBeInTheDocument();
    expect(post).toHaveBeenCalledWith(
      "/auth/logout",
      { refreshToken: session.refreshToken },
      { headers: { Authorization: "Bearer test-access" } },
    );
  });
});

describe("Authorization and accounts", () => {
  it("redirects unauthenticated visitors", async () => {
    mount(
      <Routes>
        <Route element={<DashboardLayout />}>
          <Route path="/dashboard" element={<p>Private</p>} />
        </Route>
        <Route path="/login" element={<p>Login destination</p>} />
      </Routes>,
      null,
      "/dashboard",
    );
    expect(await screen.findByText("Login destination")).toBeInTheDocument();
  });
  it("shows customer navigation only", () => {
    mount(<DashboardLayout />);
    expect(
      screen.getByRole("link", { name: "Transactions" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("link", { name: "Customers & accounts" }),
    ).not.toBeInTheDocument();
  });
  it("shows staff navigation only", () => {
    mount(<DashboardLayout />, {
      ...session,
      user: { ...session.user, roles: ["BANKER"] },
    });
    expect(
      screen.getByRole("link", { name: "Customers & accounts" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("link", { name: "Transactions" }),
    ).not.toBeInTheDocument();
  });
  it("displays account empty state", async () => {
    vi.mocked(getAccounts).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    mount(<DashboardPage />);
    expect(await screen.findByText("No accounts yet")).toBeInTheDocument();
  });
  it("displays masked account and balance", async () => {
    mount(<DashboardPage />);
    expect(await screen.findByText("Checking")).toBeInTheDocument();
    expect(screen.getByText("•••• 0001")).toBeInTheDocument();
    expect(screen.getAllByText("$500.00").length).toBeGreaterThan(0);
  });
});

describe("Banking forms", () => {
  it("rejects negative transaction amounts", async () => {
    mount(<TransactionsPage />);
    await screen.findAllByRole("option", { name: /CHECKING/ });
    fireEvent.change(screen.getAllByLabelText("Account", { exact: true })[0], {
      target: { value: account.id },
    });
    fireEvent.change(screen.getByLabelText("Amount (USD)"), {
      target: { value: "-10" },
    });
    await userEvent.click(
      screen.getByRole("button", { name: "Submit transaction" }),
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "positive amount",
    );
    expect(moveMoney).not.toHaveBeenCalled();
  });
  it("rejects reversed statement dates", async () => {
    mount(<StatementsPage />);
    await screen.findAllByRole("option", { name: /CHECKING/ });
    fireEvent.change(screen.getByLabelText("Account", { exact: true }), {
      target: { value: account.id },
    });
    fireEvent.change(screen.getByLabelText("Start date (UTC)"), {
      target: { value: "2026-02-01" },
    });
    fireEvent.change(screen.getByLabelText("End date (inclusive, UTC)"), {
      target: { value: "2026-01-01" },
    });
    await userEvent.click(
      screen.getByRole("button", { name: "Generate statement" }),
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "valid date range",
    );
    expect(getStatement).not.toHaveBeenCalled();
  });
  it("shows specific incorrect current password error", async () => {
    const error = new AxiosError("Unauthorized");
    Object.assign(error, {
      response: { data: { message: "Current password is incorrect." } },
    });
    vi.mocked(changePassword).mockRejectedValue(error);
    mount(<ProfilePage />);
    fireEvent.change(screen.getByLabelText("Current password"), {
      target: { value: "wrong-password" },
    });
    fireEvent.change(screen.getByLabelText("New password", { exact: true }), {
      target: { value: "NewPassword123!" },
    });
    fireEvent.change(screen.getByLabelText("Confirm new password"), {
      target: { value: "NewPassword123!" },
    });
    await userEvent.click(
      screen.getByRole("button", { name: "Change password" }),
    );
    await waitFor(() =>
      expect(screen.getByRole("alert")).toHaveTextContent(
        "Current password is incorrect.",
      ),
    );
    expect(signOut).not.toHaveBeenCalled();
  });
});
