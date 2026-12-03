type Option = { code: string; name: string }

type Props = {
  id: string
  label: string
  value: string
  options: Option[]
  onChange: (value: string) => void
  disabled?: boolean
}

// Pure controlled UI; caller owns authorization and data fetching.
export function CatalogSelect({ id, label, value, options, onChange, disabled }: Props) {
  return <div className="catalog-select">
    <label htmlFor={id}>{label}</label>
    <select id={id} value={value} disabled={disabled || options.length === 0}
      onChange={event => onChange(event.target.value)}>
      <option value="">-- Chọn giá trị --</option>
      {options.map(option => <option key={option.code} value={option.code}>
        {option.name}
      </option>)}
    </select>
  </div>
}
