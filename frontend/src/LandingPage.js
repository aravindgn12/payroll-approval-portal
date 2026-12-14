import { Link } from "react-router-dom";
import "./LandingPage.css";

const steps = [
  ["Create a batch", "Enter individual payments or import a spreadsheet. Check totals against the selected account."],
  ["Review the details", "Inspect the batch, its currency and the number of approvals required."],
  ["Record a decision", "Sign in as an approver to confirm or reject a batch. Review processed batches in the dashboard."]
];

export default function LandingPage() {
  return (
    <main className="payroll-intro">
      <div className="payroll-wrap">
        <header><strong>◈ &nbsp; Payroll Approval Portal</strong><span>LOCAL DEMO</span></header>
        <section>
          <div className="payroll-kicker">OPERATIONS &nbsp; / &nbsp; BATCH PAYMENTS</div>
          <h1>From payroll entry<br />to <em>final approval.</em></h1>
          <p>Explore both sides of a payroll review with operator and approver accounts. Use synthetic data only.</p>
          <Link to="/login">Sign in to the demo &nbsp; →</Link>
        </section>
        <ol>{steps.map(([title, description], i) => (
          <li key={title}><b>0{i + 1}</b><h2>{title}</h2><p>{description}</p></li>
        ))}</ol>
      </div>
    </main>
  );
}
