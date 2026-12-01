<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Terms and Conditions | Sellspark HRMS</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700&display=swap" rel="stylesheet">
    <link rel="stylesheet" href="/plugins/bootstrap/css/bootstrap.min.css" />
    <link rel="stylesheet" href="/css/design-system/design-tokens.css" />
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css" />
    <style>
        body {
            font-family: var(--hrms-font-sans);
            background-color: var(--hrms-canvas);
            color: var(--hrms-ink-2);
            line-height: 1.6;
        }
        .terms-header {
            background-color: var(--hrms-ink);
            color: var(--hrms-inverse);
            padding: 40px 0;
            text-align: center;
            margin-bottom: 40px;
        }
        .terms-header h1 {
            font-weight: var(--hrms-weight-bold);
            margin-bottom: 10px;
        }
        .terms-header p {
            opacity: 0.8;
            font-size: 1.1rem;
        }
        .terms-container {
            max-width: 900px;
            margin: 0 auto 50px auto;
            background: var(--hrms-surface);
            border-radius: var(--hrms-radius-xl);
            box-shadow: var(--hrms-shadow-sm);
            padding: 40px;
        }
        .terms-section {
            margin-bottom: 30px;
        }
        .terms-section h2 {
            font-size: var(--hrms-text-3xl);
            color: var(--hrms-ink);
            border-bottom: 2px solid var(--hrms-line-soft);
            padding-bottom: 10px;
            margin-bottom: 20px;
            font-weight: var(--hrms-weight-semibold);
            display: flex;
            align-items: center;
        }
        .terms-section h2 i {
            margin-right: 10px;
            color: var(--hrms-muted);
        }
        .terms-section p {
            margin-bottom: 15px;
            color: var(--hrms-ink-2);
        }
        .terms-section ul {
            margin-bottom: 15px;
            color: var(--hrms-ink-2);
        }
        .terms-section ul li {
            margin-bottom: 8px;
        }
        .highlight-box {
            background-color: var(--hrms-line-soft);
            border-left: 4px solid var(--hrms-ink);
            padding: 15px;
            border-radius: var(--hrms-radius-sm);
            margin-bottom: 20px;
        }
        .btn-back {
            display: inline-flex;
            align-items: center;
            padding: 10px 20px;
            background-color: var(--hrms-line-soft);
            color: var(--hrms-ink);
            text-decoration: none;
            border-radius: var(--hrms-radius-sm);
            font-weight: var(--hrms-weight-medium);
            transition: background-color var(--hrms-transition);
        }
        .btn-back:hover {
            background-color: var(--hrms-line);
            color: var(--hrms-ink);
        }
        .btn-back i {
            margin-right: 8px;
        }
    </style>
</head>
<body>

    <div class="terms-header">
        <div class="container">
            <h1>Terms of Service and Privacy Policy</h1>
            <p>Effective Date: April 15, 2026 | Last Updated: April 15, 2026</p>
        </div>
    </div>

    <div class="container terms-container">
        <div class="mb-4">
            <p>Welcome to Sellspark HRMS. These Terms of Service and Privacy Policy govern your use of our platform and outline how we collect, use, and protect your organizational and personal data.</p>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-check-circle"></i> 1. User Consent and Voluntary Submission</h2>
            <p>By accessing or using the Sellspark HRMS platform and uploading any documents, you explicitly consent to the collection, storage, and processing of sensitive personal and organizational documents. These documents may include, but are not limited to:</p>
            <ul>
                <li>Aadhaar Card (Unique Identification Authority of India)</li>
                <li>PAN (Permanent Account Number) Card</li>
                <li>GST (Goods and Services Tax) Registration Certificate</li>
                <li>TAN (Tax Deduction and Collection Account Number) Certificate</li>
            </ul>
            <div class="highlight-box">
                <p class="mb-0"><strong>Voluntary Action:</strong> A clear statement that all documents submitted through this platform are provided voluntarily and with your explicit, informed consent.</p>
            </div>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-database"></i> 2. Purpose of Data Collection and Authorization</h2>
            <p>You authorize Sellspark HRMS to store, process, and use the submitted documents strictly for the following purposes:</p>
            <ul>
                <li><strong>Employee and Organization Verification:</strong> Establishing the authenticity of the organization and its representatives on the platform.</li>
                <li><strong>Compliance:</strong> Ensuring adherence to local, state, and federal regulatory requirements.</li>
                <li><strong>Internal HR Operations:</strong> Facilitating payroll processing, tax calculations, and general administrative HR operations within the platform.</li>
            </ul>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-gavel"></i> 3. Authorized Usage and Disclosure</h2>
            <p>While we prioritize your privacy, you explicitly acknowledge and grant Sellspark HRMS the right to use or disclose these documents to:</p>
            <ul>
                <li>Contact you or authorized representatives regarding your account status or verification issues.</li>
                <li>Respond to lawful requests, subpoenas, or legal obligations imposed by government authorities.</li>
                <li>Present documents in the event of legal proceedings, audits, or disputes, if required by law or as instructed by our authorized legal advisors.</li>
            </ul>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-shield-alt"></i> 4. Data Protection and Privacy Assurances</h2>
            <p>We are fully committed to protecting your sensitive information. We implement industry-standard data protection measures, which include:</p>
            <ul>
                <li><strong>Secure Storage:</strong> All documents are encrypted both in transit and at rest using advanced encryption protocols.</li>
                <li><strong>Restricted Access:</strong> Access to uploaded documents is strictly limited to authorized personnel only, on a need-to-know basis for verification purposes.</li>
                <li><strong>No Unauthorized Sharing:</strong> We do not sell, rent, or trade your sensitive documents to third parties for marketing purposes.</li>
            </ul>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-user-shield"></i> 5. Limitations of Liability</h2>
            <p>While we take every reasonable precaution to secure your data, Sellspark HRMS cannot guarantee absolute security against advanced cyber threats. We shall not be held liable for:</p>
            <ul>
                <li>Data breaches or misuse resulting from vulnerabilities outside of our platform's direct control (e.g., compromised user devices or networks).</li>
                <li>Any consequential or incidental damages arising from the unauthorized access to your documents, provided Sellspark HRMS has adhered to standard security practices.</li>
            </ul>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-tasks"></i> 6. User Responsibilities</h2>
            <p>As a user, you are responsible for ensuring the accuracy and legitimacy of all documents and information submitted. Uploading forged, tampered, or fraudulent documents is strictly prohibited and may result in immediate account termination and legal action.</p>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-trash-alt"></i> 7. Termination and Data Retention</h2>
            <p>Upon termination of your account or organization's relationship with Sellspark HRMS, we will retain your documents only for as long as necessary to comply with legal, tax, or regulatory obligations in India. Once these obligations are fulfilled, your sensitive documents will be permanently and securely deleted from our servers.</p>
        </div>

        <div class="terms-section">
            <h2><i class="fas fa-balance-scale"></i> 8. Governing Law and Dispute Resolution</h2>
            <p>These terms are governed by and construed in accordance with the laws of India. Any disputes arising from or relating to these terms, including data privacy and document usage, shall be subject to the exclusive jurisdiction of the competent courts in India.</p>
        </div>

        <div class="text-center mt-5">
            <button onclick="window.close()" class="btn-back"><i class="fas fa-times"></i> Close Window</button>
        </div>
    </div>

</body>
</html>
