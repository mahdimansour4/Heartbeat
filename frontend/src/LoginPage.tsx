export function LoginPage() {
  const loginFailed = new URLSearchParams(window.location.search).get('error') === 'login'

  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 p-4">
      <div className="w-full max-w-sm rounded-lg border border-slate-200 bg-white p-8">
        <h1 className="text-2xl font-semibold text-slate-900">Heartbeat</h1>
        <p className="mt-2 text-slate-600">Uptime monitoring and public status pages.</p>
        {loginFailed && (
          <p role="alert" className="mt-4 text-sm text-red-700">
            GitHub login didn’t complete. Please try again.
          </p>
        )}
        <a
          href="/oauth2/authorization/github"
          className="mt-6 block rounded-md bg-slate-900 px-4 py-2 text-center font-medium text-white hover:bg-slate-700"
        >
          Continue with GitHub
        </a>
      </div>
    </main>
  )
}
