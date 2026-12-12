{{/*
A Service for one Spring Boot app. The type comes from service.type
(ClusterIP when it is not set).
*/}}
{{- define "peoplebank.service" -}}
{{- if not .Values.global }}
{{- fail (printf "%s: .Values.global is not set. Install this chart through peoplebank-platform, not on its own. See helm/README.md." .Chart.Name) }}
{{- end }}
apiVersion: v1
kind: Service
metadata:
  name: {{ .Values.serviceName }}
  namespace: {{ .Values.global.namespace }}
  labels:
    {{- include "peoplebank.labels" (dict "ctx" . "name" .Values.appLabel) | nindent 4 }}
spec:
  selector:
    app: {{ .Values.appLabel }}
  type: {{ .Values.service.type | default "ClusterIP" }}
  ports:
    - name: http
      protocol: TCP
      port: {{ .Values.service.port }}
      targetPort: {{ .Values.service.targetPort }}
{{- end -}}
