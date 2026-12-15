import { lazy, Suspense } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { Toaster } from "sonner";

import { AuthProvider } from "@/features/auth/AuthProvider";
import { AuthLayout } from "@/layouts/AuthLayout";
import { DashboardLayout } from "@/layouts/DashboardLayout";

const LoginPage = lazy(() =>
  import("@/pages/auth/LoginPage").then((module) => ({
    default: module.LoginPage,
  })),
);

const RegisterPage = lazy(() =>
  import("@/pages/auth/RegisterPage").then((module) => ({
    default: module.RegisterPage,
  })),
);

const DashboardPage = lazy(() =>
  import("@/pages/customer/DashboardPage").then((module) => ({
    default: module.DashboardPage,
  })),
);

const TransactionsPage = lazy(() =>
  import("@/pages/customer/TransactionsPage").then((module) => ({
    default: module.TransactionsPage,
  })),
);

const StatementsPage = lazy(() =>
  import("@/pages/customer/StatementsPage").then((module) => ({
    default: module.StatementsPage,
  })),
);

const ProfilePage = lazy(() =>
  import("@/pages/ProfilePage").then((module) => ({
    default: module.ProfilePage,
  })),
);

const StaffPage = lazy(() =>
  import("@/pages/staff/StaffPage").then((module) => ({
    default: module.StaffPage,
  })),
);

const StaffOverview = lazy(() =>
  import("@/pages/staff/StaffPage").then((module) => ({
    default: module.StaffOverview,
  })),
);

const queryClient = new QueryClient();

function PageLoader() {
  return (
    <div
      className="flex min-h-[40vh] items-center justify-center"
      role="status"
      aria-live="polite"
    >
      <div className="flex flex-col items-center gap-3">
        <div
          className="h-8 w-8 animate-spin rounded-full border-4 border-muted border-t-primary"
          aria-hidden="true"
        />
        <p className="text-sm text-muted-foreground">Loading Finova...</p>
      </div>
    </div>
  );
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <Suspense fallback={<PageLoader />}>
            <Routes>
              <Route element={<DashboardLayout />}>
                <Route path="/dashboard" element={<StaffOverview />} />
                <Route path="/staff" element={<StaffPage />} />
                <Route
                  path="/accounts"
                  element={<DashboardPage accountsOnly />}
                />
                <Route path="/transactions" element={<TransactionsPage />} />
                <Route path="/statements" element={<StatementsPage />} />
                <Route path="/profile" element={<ProfilePage />} />
              </Route>

              <Route element={<AuthLayout />}>
                <Route path="/login" element={<LoginPage />} />
                <Route path="/register" element={<RegisterPage />} />
              </Route>

              <Route path="*" element={<Navigate to="/login" replace />} />
            </Routes>
          </Suspense>

          <Toaster richColors position="top-right" />
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}
