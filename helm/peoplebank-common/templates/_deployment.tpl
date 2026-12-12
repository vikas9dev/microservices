{{/*
A Deployment for one Spring Boot app.

It needs .Values.global, which Helm passes down from peoplebank-platform.
Without it the chart stops with a clear error, instead of rendering a
Deployment that points to a ConfigMap that does not exist.

Each service chart picks its environment variables with on/off flags in its
values.yaml (profileEnabled, configImportEnabled, discoveryEnabled, jwkEnabled,
redisEnabled, kafkaEnabled, otelEnabled). The values come from the shared
ConfigMap. containerPort turns on the container port and the three probes.
serviceAccountName (discovery server only) runs the pod under that ServiceAccount.
*/}}
{{- define "peoplebank.deployment" -}}
{{- if not .Values.global }}
{{- fail (printf "%s: .Values.global is not set. This is a dependency chart: install it through peoplebank-platform (which sets global.namespace, global.configMapName and the rest), not on its own. See helm/README.md." .Chart.Name) }}
{{- end }}
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ .Values.deploymentName }}
  namespace: {{ .Values.global.namespace }}
  labels:
    {{- include "peoplebank.labels" (dict "ctx" . "name" .Values.appLabel) | nindent 4 }}
spec:
  replicas: {{ .Values.replicaCount }}
  selector:
    matchLabels:
      app: {{ .Values.appLabel }}
  template:
    metadata:
      labels:
        {{- include "peoplebank.podLabels" (dict "ctx" . "name" .Values.appLabel) | nindent 8 }}
    spec:
      {{- /* Only the discovery server sets one: its ServiceAccount may read the Kubernetes API. */}}
      {{- with .Values.serviceAccountName }}
      serviceAccountName: {{ . }}
      {{- end }}
      containers:
        - name: {{ .Values.appLabel }}
          image: "{{ .Values.image.repository }}:{{ .Values.image.tag }}"
          {{- /* Left out when empty, so Kubernetes uses its own default. */}}
          {{- with .Values.image.pullPolicy }}
          imagePullPolicy: {{ . }}
          {{- end }}
          {{- if .Values.containerPort }}
          ports:
            - name: http
              containerPort: {{ .Values.containerPort }}
          {{- end }}
          env:
            {{- /* The config server leaves this out: it has its own name in application.yml. */}}
            {{- with .Values.springApplicationName }}
            - name: SPRING_APPLICATION_NAME
              value: {{ . | quote }}
            {{- end }}
            {{- if .Values.profileEnabled }}
            - name: SPRING_PROFILES_ACTIVE
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: SPRING_PROFILES_ACTIVE
            {{- end }}
            {{- if .Values.configImportEnabled }}
            - name: SPRING_CONFIG_IMPORT
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: SPRING_CONFIG_IMPORT
            {{- end }}
            {{- if .Values.discoveryEnabled }}
            - name: SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: SPRING_CLOUD_KUBERNETES_DISCOVERY_DISCOVERY_SERVER_URL
            {{- end }}
            {{- if .Values.jwkEnabled }}
            - name: SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK-SET-URI
            {{- end }}
            {{- if .Values.redisEnabled }}
            - name: SPRING_DATA_REDIS_CONNECT-TIMEOUT
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: REDIS_CONNECT_TIMEOUT
            - name: SPRING_DATA_REDIS_HOST
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: REDIS_HOST
            - name: SPRING_DATA_REDIS_PORT
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: REDIS_PORT
            - name: SPRING_DATA_REDIS_TIMEOUT
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: REDIS_TIMEOUT
            {{- end }}
            {{- if .Values.kafkaEnabled }}
            - name: SPRING_CLOUD_STREAM_KAFKA_BINDER_BROKERS
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: KAFKA_BROKER
            {{- end }}
            {{- if .Values.otelEnabled }}
            - name: MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: OTLP_TRACES_ENDPOINT
            - name: MANAGEMENT_OPENTELEMETRY_LOGGING_EXPORT_OTLP_ENDPOINT
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: OTLP_LOGS_ENDPOINT
            - name: MANAGEMENT_OTLP_METRICS_EXPORT_URL
              valueFrom:
                configMapKeyRef:
                  name: {{ .Values.global.configMapName }}
                  key: OTLP_METRICS_ENDPOINT
            {{- end }}
          resources:
            {{- toYaml .Values.resources | nindent 12 }}
          {{- /* Spring Boot Actuator probes. The startup probe gives the app time to start; the other two begin after it passes. */}}
          {{- if .Values.containerPort }}
          startupProbe:
            httpGet:
              path: /actuator/health/readiness
              port: {{ .Values.containerPort }}
            failureThreshold: {{ .Values.startupProbe.failureThreshold }}
            periodSeconds: {{ .Values.startupProbe.periodSeconds }}
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: {{ .Values.containerPort }}
            periodSeconds: 10
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: {{ .Values.containerPort }}
            periodSeconds: 15
          {{- end }}
{{- end -}}
