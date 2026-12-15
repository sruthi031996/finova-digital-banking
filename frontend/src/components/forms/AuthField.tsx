import { useState } from 'react'
import type { ComponentProps } from 'react'
import { Eye, EyeOff } from 'lucide-react'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

type Props = ComponentProps<'input'> & { id: string; label: string; error?: string }

export function AuthField({ id, label, error, type, ...props }: Props) {
  const [visible, setVisible] = useState(false)
  const password = type === 'password'
  return (
    <div className="space-y-2">
      <Label htmlFor={id}>{label}</Label>
      <div className="relative">
        <Input {...props} id={id} type={password && visible ? 'text' : type} aria-invalid={!!error} aria-describedby={error ? `${id}-error` : undefined} className={`h-11 ${password ? 'pr-12' : ''}`} />
        {password && <button type="button" className="absolute inset-y-0 right-0 flex items-center px-3 text-muted-foreground" aria-label={visible ? 'Hide password' : 'Show password'} onClick={() => setVisible(v => !v)}>{visible ? <EyeOff size={18} /> : <Eye size={18} />}</button>}
      </div>
      {error && <p id={`${id}-error`} role="alert" className="text-sm text-destructive">{error}</p>}
    </div>
  )
}
