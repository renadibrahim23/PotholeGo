import { useEffect, useState } from 'react'
import { api } from '../api.js'

const emptyData = {
  beneficiaries: [],
  needs: [],
  programs: [],
  enrollments: [],
  resourcesServices: [],
  distributions: [],
  impactAssessments: [],
  needOffers: [],
}

export default function BeneficiaryManagement({ users, campaigns }) {
  const [data, setData] = useState(emptyData)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [activeTab, setActiveTab] = useState('people')
  const [beneficiaryForm, setBeneficiaryForm] = useState({
    name: '', type: 'COMMUNITY', residentUserId: '', serviceArea: '',
  })
  const [needForm, setNeedForm] = useState({
    beneficiaryId: '', category: '', description: '', priority: 'MEDIUM',
  })
  const [programForm, setProgramForm] = useState({
    name: '', description: '', campaignId: '', startsOn: '', endsOn: '',
  })
  const [enrollmentChoices, setEnrollmentChoices] = useState({})
  const [resourceForm, setResourceForm] = useState({
    name: '', description: '', type: 'RESOURCE', unit: '',
  })
  const [distributionForm, setDistributionForm] = useState({
    enrollmentId: '', resourceServiceId: '', quantity: '', deliveredAt: '', notes: '',
  })
  const [assessmentForm, setAssessmentForm] = useState({
    enrollmentId: '', metricName: '', baselineValue: '', followUpValue: '',
    unit: '', assessedAt: '', notes: '',
  })

  const refresh = () => api.beneficiaryManagement().then(setData)
  useEffect(() => {
    refresh().catch((e) => setError(e.message))
  }, [])

  const submit = async (operation, successMessage, reset) => {
    setError('')
    setMessage('')
    try {
      await operation
      await refresh()
      if (reset) reset()
      setMessage(successMessage)
    } catch (e) {
      setError(e.message)
    }
  }

  const setStatus = (operation) => submit(operation, 'Beneficiary records updated.')
  const residents = users.filter((u) => u.role === 'Resident')
  const beneficiaryName = (id) => data.beneficiaries.find((b) => b.id === id)?.name || `#${id}`
  const programName = (id) => data.programs.find((p) => p.id === id)?.name || `#${id}`
  const enrollmentName = (id) => {
    const enrollment = data.enrollments.find((e) => e.id === id)
    return enrollment
      ? `${beneficiaryName(enrollment.beneficiaryId)} — ${programName(enrollment.programId)}`
      : `#${id}`
  }
  const resourceName = (id) => data.resourcesServices.find((r) => r.id === id)?.name || `#${id}`
  const enrollmentsFor = (programId) => data.enrollments.filter((e) => e.programId === programId)
  const offersFor = (needId) => data.needOffers.filter((offer) => offer.needId === needId)
  const availableBeneficiariesFor = (programId) => {
    const enrolledIds = new Set(enrollmentsFor(programId).map((e) => e.beneficiaryId))
    return data.beneficiaries.filter((b) => b.active && !enrolledIds.has(b.id))
  }
  const enrollBeneficiary = (event, programId) => {
    event.preventDefault()
    const beneficiaryId = enrollmentChoices[programId]
    if (!beneficiaryId) return
    submit(api.enrollBeneficiary(programId, Number(beneficiaryId)), 'Beneficiary enrolled.', () =>
      setEnrollmentChoices((choices) => ({ ...choices, [programId]: '' })))
  }

  return (
    <section className="beneficiary-management">
      <div className="section-head">
        <h2>Beneficiary management</h2>
        <button onClick={() => refresh().catch((e) => setError(e.message))}>Refresh</button>
      </div>
      <p className="muted">
        Track communities and residents served, their needs, program enrollment, delivered support, and outcomes.
      </p>
      {error && <div className="error">{error}</div>}
      {message && <div className="ok">{message}</div>}

      <nav className="beneficiary-tabs" aria-label="Beneficiary management sections">
        {[
          ['people', 'Beneficiaries & needs'],
          ['programs', 'Programs & enrollment'],
          ['resources', 'Resources & distributions'],
          ['impact', 'Impact assessments'],
        ].map(([tab, label]) => (
          <button
            key={tab}
            className={activeTab === tab ? 'beneficiary-tab active' : 'beneficiary-tab'}
            aria-current={activeTab === tab ? 'page' : undefined}
            onClick={() => setActiveTab(tab)}
          >
            {label}
          </button>
        ))}
      </nav>

      {activeTab === 'people' && (
        <>
      <h3>Beneficiaries</h3>
      <form className="panel-form" onSubmit={(e) => {
        e.preventDefault()
        const body = {
          ...beneficiaryForm,
          residentUserId: beneficiaryForm.residentUserId ? Number(beneficiaryForm.residentUserId) : null,
        }
        submit(api.createBeneficiary(body), 'Beneficiary created.', () =>
          setBeneficiaryForm({ name: '', type: 'COMMUNITY', residentUserId: '', serviceArea: '' }))
      }}>
        <div className="two">
          <label>Name<input required maxLength="200" value={beneficiaryForm.name}
            onChange={(e) => setBeneficiaryForm({ ...beneficiaryForm, name: e.target.value })} /></label>
          <label>Beneficiary type
            <select value={beneficiaryForm.type}
              onChange={(e) => setBeneficiaryForm({ ...beneficiaryForm, type: e.target.value })}>
              <option value="COMMUNITY">Community</option>
              <option value="INDIVIDUAL">Individual</option>
              <option value="HOUSEHOLD">Household</option>
              <option value="ORGANIZATION">Organization</option>
            </select>
          </label>
        </div>
        <div className="two">
          <label>Service area<input required maxLength="200" value={beneficiaryForm.serviceArea}
            onChange={(e) => setBeneficiaryForm({ ...beneficiaryForm, serviceArea: e.target.value })} /></label>
          <label>Link resident (optional)
            <select value={beneficiaryForm.residentUserId}
              onChange={(e) => setBeneficiaryForm({ ...beneficiaryForm, residentUserId: e.target.value })}>
              <option value="">Not linked</option>
              {residents.map((resident) => (
                <option key={resident.id} value={resident.id}>{resident.name} (#{resident.id})</option>
              ))}
            </select>
          </label>
        </div>
        <button className="primary">Add beneficiary</button>
      </form>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Name</th><th>Type</th><th>Service area</th><th>Resident</th><th>Status</th><th /></tr></thead>
          <tbody>
            {data.beneficiaries.map((beneficiary) => (
              <tr key={beneficiary.id}>
                <td>{beneficiary.name}</td>
                <td>{beneficiary.type}</td>
                <td>{beneficiary.serviceArea}</td>
                <td>{beneficiary.residentUserId ? `#${beneficiary.residentUserId}` : 'Community'}</td>
                <td><span className="badge">{beneficiary.active ? 'Active' : 'Inactive'}</span></td>
                <td className="actions">
                  <button onClick={() => setStatus(api.updateBeneficiaryActive(beneficiary.id, !beneficiary.active))}>
                    {beneficiary.active ? 'Deactivate' : 'Reactivate'}
                  </button>
                </td>
              </tr>
            ))}
            {data.beneficiaries.length === 0 && <tr><td colSpan="6" className="muted">No beneficiaries yet.</td></tr>}
          </tbody>
        </table>
      </div>

      <h3>Needs</h3>
      <form className="panel-form" onSubmit={(e) => {
        e.preventDefault()
        const { beneficiaryId, ...body } = needForm
        submit(api.createBeneficiaryNeed(Number(beneficiaryId), body), 'Need recorded.', () =>
          setNeedForm({ beneficiaryId: '', category: '', description: '', priority: 'MEDIUM' }))
      }}>
        <div className="two">
          <label>Beneficiary
            <select required value={needForm.beneficiaryId}
              onChange={(e) => setNeedForm({ ...needForm, beneficiaryId: e.target.value })}>
              <option value="">Choose beneficiary</option>
              {data.beneficiaries.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </select>
          </label>
          <label>Category<input required maxLength="100" value={needForm.category}
            onChange={(e) => setNeedForm({ ...needForm, category: e.target.value })} /></label>
        </div>
        <div className="two">
          <label>Priority
            <select value={needForm.priority} onChange={(e) => setNeedForm({ ...needForm, priority: e.target.value })}>
              <option>LOW</option><option>MEDIUM</option><option>HIGH</option><option>URGENT</option>
            </select>
          </label>
          <label>Description<textarea required maxLength="4000" value={needForm.description}
            onChange={(e) => setNeedForm({ ...needForm, description: e.target.value })} /></label>
        </div>
        <button className="primary" disabled={!data.beneficiaries.length}>Record need</button>
      </form>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Beneficiary</th><th>Need</th><th>Priority</th><th>Identified</th><th>Status</th><th>Offers</th><th /></tr></thead>
          <tbody>
            {data.needs.map((need) => {
              const offers = offersFor(need.id)
              return (
                <tr key={need.id}>
                  <td>{beneficiaryName(need.beneficiaryId)}</td>
                  <td><strong>{need.category}</strong><br />{need.description}</td>
                  <td>
                    <span className={`badge need-priority-${need.priority.toLowerCase()}`}>
                      {need.priority}
                    </span>
                  </td>
                  <td className="beneficiary-need-identified">
                    {need.identifiedAt
                      ? new Date(`${need.identifiedAt}T00:00:00`).toLocaleDateString(undefined, {
                        month: 'short', day: 'numeric', year: 'numeric',
                      })
                      : '—'}
                  </td>
                  <td><span className="badge">{need.status}</span></td>
                  <td>
                    {offers.length === 0 ? <span className="muted">None</span> : offers.map((offer) => (
                      <div className="need-offer" key={offer.id}>
                        <strong>{offer.userName}</strong><br />
                        <span>{offer.userEmail} · {new Date(offer.offeredAt).toLocaleString()}</span>
                      </div>
                    ))}
                  </td>
                  <td className="actions">
                    <button onClick={() => setStatus(api.updateBeneficiaryNeedStatus(
                      need.id, need.status === 'OPEN' ? 'MET' : 'OPEN'))}>
                      {need.status === 'OPEN' ? 'Mark met' : 'Reopen'}
                    </button>
                  </td>
                </tr>
              )
            })}
            {data.needs.length === 0 && <tr><td colSpan="7" className="muted">No needs recorded yet.</td></tr>}
          </tbody>
        </table>
      </div>
        </>
      )}

      {activeTab === 'programs' && (
        <>
      <h3>Community programs</h3>
      <form className="panel-form" onSubmit={(e) => {
        e.preventDefault()
        const body = {
          ...programForm,
          campaignId: programForm.campaignId ? Number(programForm.campaignId) : null,
          startsOn: programForm.startsOn || null,
          endsOn: programForm.endsOn || null,
        }
        submit(api.createCommunityProgram(body), 'Program created.', () =>
          setProgramForm({ name: '', description: '', campaignId: '', startsOn: '', endsOn: '' }))
      }}>
        <div className="two">
          <label>Name<input required maxLength="200" value={programForm.name}
            onChange={(e) => setProgramForm({ ...programForm, name: e.target.value })} /></label>
          <label>Related campaign (optional)
            <select value={programForm.campaignId}
              onChange={(e) => setProgramForm({ ...programForm, campaignId: e.target.value })}>
              <option value="">None</option>
              {campaigns.map((campaign) => <option key={campaign.id} value={campaign.id}>{campaign.title}</option>)}
            </select>
          </label>
        </div>
        <div className="two">
          <label>Starts<input type="date" value={programForm.startsOn}
            onChange={(e) => setProgramForm({ ...programForm, startsOn: e.target.value })} /></label>
          <label>Ends<input type="date" value={programForm.endsOn}
            onChange={(e) => setProgramForm({ ...programForm, endsOn: e.target.value })} /></label>
        </div>
        <label>Description<textarea required maxLength="4000" value={programForm.description}
          onChange={(e) => setProgramForm({ ...programForm, description: e.target.value })} /></label>
        <button className="primary">Create program</button>
      </form>
      <div className="program-list">
        {data.programs.map((program) => {
          const enrolled = enrollmentsFor(program.id)
          const available = availableBeneficiariesFor(program.id)
          return (
            <article className="program-card" key={program.id}>
              <div className="program-card-heading">
                <div>
                  <h4>{program.name}</h4>
                  <p>{program.description}</p>
                </div>
                <div className="program-card-actions">
                  <span className="badge">ACTIVE</span>
                  <button
                    className="danger"
                    onClick={() => confirm(
                      `Delete "${program.name}" and all its enrollments, distributions, and impact assessments? This cannot be undone.`,
                    ) && submit(api.deleteCommunityProgram(program.id), 'Program and related records deleted.')}
                  >
                    Delete
                  </button>
                </div>
              </div>
              <p className="program-meta">
                {program.campaignId ? `Campaign #${program.campaignId}` : 'No linked campaign'}
                {' · '}
                {program.startsOn || 'No start date'}{program.endsOn ? ` – ${program.endsOn}` : ''}
              </p>
              <details className="program-participants">
                <summary>Participants ({enrolled.length})</summary>
                <form className="program-enroll-form" onSubmit={(e) => enrollBeneficiary(e, program.id)}>
                  <select
                    required
                    aria-label={`Choose a beneficiary for ${program.name}`}
                    value={enrollmentChoices[program.id] || ''}
                    onChange={(e) => setEnrollmentChoices({ ...enrollmentChoices, [program.id]: e.target.value })}
                    disabled={!available.length}
                  >
                    <option value="">Choose beneficiary to enroll</option>
                    {available.map((beneficiary) => (
                      <option key={beneficiary.id} value={beneficiary.id}>{beneficiary.name}</option>
                    ))}
                  </select>
                  <button className="primary" disabled={!available.length}>Enroll beneficiary</button>
                </form>
                {!available.length && (
                  <p className="muted">No unassigned active beneficiaries are available for this program.</p>
                )}
                {enrolled.length ? (
                  <div className="program-participant-list">
                    {enrolled.map((enrollment) => (
                      <div className="program-participant" key={enrollment.id}>
                        <div>
                          <strong>{beneficiaryName(enrollment.beneficiaryId)}</strong>
                          <span>Enrolled {enrollment.enrolledAt}</span>
                        </div>
                        <label>
                          Enrollment status
                          <select
                            aria-label={`Enrollment status for ${beneficiaryName(enrollment.beneficiaryId)}`}
                            value={enrollment.status}
                            onChange={(e) => setStatus(
                              api.updateProgramEnrollmentStatus(enrollment.id, e.target.value))}
                          >
                            <option>ACTIVE</option><option>COMPLETED</option><option>WITHDRAWN</option>
                          </select>
                        </label>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="muted">No beneficiaries enrolled yet.</p>
                )}
              </details>
            </article>
          )
        })}
        {data.programs.length === 0 && <p className="muted">No programs yet.</p>}
      </div>
        </>
      )}

      {activeTab === 'resources' && (
        <>
      <h3>Resources and services</h3>
      <form className="panel-form" onSubmit={(e) => {
        e.preventDefault()
        submit(api.createResourceService(resourceForm), 'Resource or service added.', () =>
          setResourceForm({ name: '', description: '', type: 'RESOURCE', unit: '' }))
      }}>
        <div className="two">
          <label>Name<input required maxLength="200" value={resourceForm.name}
            onChange={(e) => setResourceForm({ ...resourceForm, name: e.target.value })} /></label>
          <label>Type
            <select value={resourceForm.type} onChange={(e) => setResourceForm({ ...resourceForm, type: e.target.value })}>
              <option value="RESOURCE">Resource</option><option value="SERVICE">Service</option>
            </select>
          </label>
        </div>
        <div className="two">
          <label>Unit (e.g. kits, hours)<input required maxLength="40" value={resourceForm.unit}
            onChange={(e) => setResourceForm({ ...resourceForm, unit: e.target.value })} /></label>
          <label>Description<input required maxLength="4000" value={resourceForm.description}
            onChange={(e) => setResourceForm({ ...resourceForm, description: e.target.value })} /></label>
        </div>
        <button className="primary">Add resource or service</button>
      </form>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Name</th><th>Type</th><th>Unit</th><th>Description</th></tr></thead>
          <tbody>
            {data.resourcesServices.map((resource) => (
              <tr key={resource.id}>
                <td>{resource.name}</td><td>{resource.type}</td><td>{resource.unit}</td><td>{resource.description}</td>
              </tr>
            ))}
            {data.resourcesServices.length === 0 && <tr><td colSpan="4" className="muted">No catalog items yet.</td></tr>}
          </tbody>
        </table>
      </div>

      <h3>Record distribution</h3>
      <form className="panel-form" onSubmit={(e) => {
        e.preventDefault()
        const { enrollmentId, ...values } = distributionForm
        const body = {
          ...values,
          resourceServiceId: Number(values.resourceServiceId),
          quantity: Number(values.quantity),
          deliveredAt: values.deliveredAt || null,
          notes: values.notes || null,
        }
        submit(api.createDistribution(Number(enrollmentId), body), 'Distribution recorded.', () =>
          setDistributionForm({ enrollmentId: '', resourceServiceId: '', quantity: '', deliveredAt: '', notes: '' }))
      }}>
        <div className="two">
          <label>Enrollment
            <select required value={distributionForm.enrollmentId}
              onChange={(e) => setDistributionForm({ ...distributionForm, enrollmentId: e.target.value })}>
              <option value="">Choose enrollment</option>
              {data.enrollments.map((item) => <option key={item.id} value={item.id}>{enrollmentName(item.id)}</option>)}
            </select>
          </label>
          <label>Resource or service
            <select required value={distributionForm.resourceServiceId}
              onChange={(e) => setDistributionForm({ ...distributionForm, resourceServiceId: e.target.value })}>
              <option value="">Choose item</option>
              {data.resourcesServices.filter((r) => r.active).map((r) =>
                <option key={r.id} value={r.id}>{r.name} ({r.unit})</option>)}
            </select>
          </label>
        </div>
        <div className="two">
          <label>Quantity<input required type="number" min="0.01" step="0.01" value={distributionForm.quantity}
            onChange={(e) => setDistributionForm({ ...distributionForm, quantity: e.target.value })} /></label>
          <label>Delivery date<input type="date" value={distributionForm.deliveredAt}
            onChange={(e) => setDistributionForm({ ...distributionForm, deliveredAt: e.target.value })} /></label>
        </div>
        <label>Notes<textarea maxLength="4000" value={distributionForm.notes}
          onChange={(e) => setDistributionForm({ ...distributionForm, notes: e.target.value })} /></label>
        <button className="primary" disabled={!data.enrollments.length || !data.resourcesServices.some((r) => r.active)}>
          Record distribution
        </button>
      </form>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Beneficiary — program</th><th>Resource/service</th><th>Quantity</th><th>Delivered</th><th>Notes</th></tr></thead>
          <tbody>
            {data.distributions.map((item) => (
              <tr key={item.id}>
                <td>{enrollmentName(item.enrollmentId)}</td>
                <td>{resourceName(item.resourceServiceId)}</td>
                <td>{item.quantity}</td><td>{item.deliveredAt}</td><td>{item.notes || '—'}</td>
              </tr>
            ))}
            {data.distributions.length === 0 && <tr><td colSpan="5" className="muted">No distributions yet.</td></tr>}
          </tbody>
        </table>
      </div>
        </>
      )}

      {activeTab === 'impact' && (
        <>
      <h3>Impact assessments</h3>
      <form className="panel-form" onSubmit={(e) => {
        e.preventDefault()
        const { enrollmentId, ...values } = assessmentForm
        const body = {
          ...values,
          baselineValue: values.baselineValue === '' ? null : Number(values.baselineValue),
          followUpValue: values.followUpValue === '' ? null : Number(values.followUpValue),
          assessedAt: values.assessedAt || null,
          notes: values.notes || null,
        }
        submit(api.createImpactAssessment(Number(enrollmentId), body), 'Impact assessment recorded.', () =>
          setAssessmentForm({
            enrollmentId: '', metricName: '', baselineValue: '', followUpValue: '',
            unit: '', assessedAt: '', notes: '',
          }))
      }}>
        <div className="two">
          <label>Enrollment
            <select required value={assessmentForm.enrollmentId}
              onChange={(e) => setAssessmentForm({ ...assessmentForm, enrollmentId: e.target.value })}>
              <option value="">Choose enrollment</option>
              {data.enrollments.map((item) => <option key={item.id} value={item.id}>{enrollmentName(item.id)}</option>)}
            </select>
          </label>
          <label>Metric<input required maxLength="120" value={assessmentForm.metricName}
            onChange={(e) => setAssessmentForm({ ...assessmentForm, metricName: e.target.value })} /></label>
        </div>
        <div className="two">
          <label>Baseline<input type="number" step="any" value={assessmentForm.baselineValue}
            onChange={(e) => setAssessmentForm({ ...assessmentForm, baselineValue: e.target.value })} /></label>
          <label>Follow-up<input type="number" step="any" value={assessmentForm.followUpValue}
            onChange={(e) => setAssessmentForm({ ...assessmentForm, followUpValue: e.target.value })} /></label>
        </div>
        <div className="two">
          <label>Unit<input required maxLength="40" value={assessmentForm.unit}
            onChange={(e) => setAssessmentForm({ ...assessmentForm, unit: e.target.value })} /></label>
          <label>Assessment date<input type="date" value={assessmentForm.assessedAt}
            onChange={(e) => setAssessmentForm({ ...assessmentForm, assessedAt: e.target.value })} /></label>
        </div>
        <label>Notes<textarea maxLength="4000" value={assessmentForm.notes}
          onChange={(e) => setAssessmentForm({ ...assessmentForm, notes: e.target.value })} /></label>
        <button className="primary" disabled={!data.enrollments.length}>Record assessment</button>
      </form>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Beneficiary — program</th><th>Metric</th><th>Baseline</th><th>Follow-up</th><th>Assessed</th><th>Notes</th></tr></thead>
          <tbody>
            {data.impactAssessments.map((item) => (
              <tr key={item.id}>
                <td>{enrollmentName(item.enrollmentId)}</td><td>{item.metricName}</td>
                <td>{item.baselineValue ?? '—'} {item.unit}</td>
                <td>{item.followUpValue ?? '—'} {item.unit}</td>
                <td>{item.assessedAt}</td><td>{item.notes || '—'}</td>
              </tr>
            ))}
            {data.impactAssessments.length === 0 &&
              <tr><td colSpan="6" className="muted">No impact assessments yet.</td></tr>}
          </tbody>
        </table>
      </div>
        </>
      )}
    </section>
  )
}
