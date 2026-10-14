package com.mindbridge.service;

public interface AdminReportService {
    byte[] export(String type, int days);
}