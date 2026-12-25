import { useState } from 'react'
import type { ComponentProps } from 'react'
import { inputClass } from './styles'

type PasswordInputProps = Omit<ComponentProps<'input'>, 'type' | 'className'>

export function PasswordInput(props: PasswordInputProps) {
  const [visible, setVisible] = useState(false)

  return (
    <div className="relative">
      <input {...props} type={visible ? 'text' : 'password'} className={`${inputClass} pr-16`} />
      <button
        type="button"
        onClick={() => setVisible((current) => !current)}
        aria-label={visible ? 'Hide password' : 'Show password'}
        aria-pressed={visible}
        className="absolute inset-y-0 right-0 px-3 text-xs font-medium text-slate-500 hover:text-slate-800"
      >
        {visible ? 'Hide' : 'Show'}
      </button>
    </div>
  )
}