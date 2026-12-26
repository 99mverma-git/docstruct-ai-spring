interface ComingSoonProps {
  title: string
  step: number
  description: string
  features: string[]
}

/** Placeholder for a page whose backend is built in a later roadmap step. */
export function ComingSoon({ title, step, description, features }: ComingSoonProps) {
  return (
    <section>
      <h1>{title}</h1>
      <div className="card coming-soon">
        <span className="badge badge-neutral">Coming in Step {step}</span>
        <p>{description}</p>
        <ul>
          {features.map((feature) => (
            <li key={feature}>{feature}</li>
          ))}
        </ul>
      </div>
    </section>
  )
}
