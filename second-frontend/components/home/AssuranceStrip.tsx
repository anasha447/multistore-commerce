const assurances = [
  { strong: "Free shipping", text: "on every order" },
  { strong: "30-day returns", text: "no questions" },
];

export function AssuranceStrip() {
  return (
    <section className="assure" aria-label="Buying assurances">
      {assurances.map(({ strong, text }) => (
        <div key={strong}>
          <strong>{strong}</strong>
          {text}
        </div>
      ))}
    </section>
  );
}
