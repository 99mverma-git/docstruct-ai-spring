import { ComingSoon } from '../components/ComingSoon'

export function UploadPage() {
  return (
    <ComingSoon
      title="Upload"
      step={3}
      description="Upload a PDF or Word document and send it for processing."
      features={[
        'Drag and drop a PDF or DOCX file',
        'See the upload accepted and queued for processing',
        'Track processing status for each file',
      ]}
    />
  )
}

export function DocumentsPage() {
  return (
    <ComingSoon
      title="Documents"
      step={5}
      description="Browse processed documents and their structured output."
      features={[
        'List of processed documents with type, issuer and date',
        'Section and component tree for each document',
        'Source page shown for every component',
        'Download the structured result as JSON or XML',
      ]}
    />
  )
}

export function ReviewPage() {
  return (
    <ComingSoon
      title="Review"
      step={7}
      description="Approve or correct components the system was not confident about."
      features={[
        'Queue of low-confidence components',
        'Approve or edit with one click',
        'Audit trail of who changed what and when',
      ]}
    />
  )
}
