pipeline {
  agent any
  options { disableConcurrentBuilds(); timeout(time: 45, unit: 'MINUTES') }
  stages {
    stage('Backend tests') { steps { dir('backend') { sh './mvnw -B clean verify' } } }
    stage('Frontend tests') { steps { dir('frontend') { sh 'npm ci && npm run lint && npm run test:coverage && npm run build' } } }
    stage('Build containers') { steps { sh 'docker build -t finova-backend:local backend && docker build -t finova-frontend:local frontend' } }
    stage('AI scenario validation') { steps { sh 'node ai-testing/validate.mjs' } }
  }
  post { always { junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'; archiveArtifacts allowEmptyArchive: true, artifacts: 'backend/target/site/jacoco/**,frontend/coverage/**' } }
}
