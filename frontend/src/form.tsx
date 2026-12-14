import type { InputHTMLAttributes, ReactNode } from 'react'

export const inputClass = 'mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2'
export const primaryButtonClass =
  'rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50'

export function ErrorMessage({ children }: { children: ReactNode }) {
  return (
    <p role="alert" className="text-sm text-red-700">
      {children}
    </p>
  )
}

interface FieldProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'onChange' | 'value'> {
  label: string
  hint?: string
  value: string
  onChange: (value: string) => void
  error?: string
}

export function Field({ label, hint, value, onChange, error, ...input }: FieldProps) {
  return (
    <label className="block text-sm">
      <span className="font-medium">{label}</span>
      {hint && <span className="ml-2 text-slate-500">{hint}</span>}
      <input
        required
        {...input}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        aria-invalid={error !== undefined}
        className={inputClass}
      />
      {error && <span className="mt-1 block text-red-700">{error}</span>}
    </label>
  )
}
